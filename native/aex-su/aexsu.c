/*
 * aexsu — Hardened native root daemon & su client for AEX TV OS
 *
 * Security & Reliability Design:
 * - Kernel SO_PEERCRED for unforgeable UID/PID verification
 * - SCM_RIGHTS for transparent stdin/stdout/stderr forwarding over /dev/aexsu.sock
 * - Strict packages.list verification (exact package, debuggable=0, root/system owned)
 * - Clean PID file management (/dev/aexsu.pid) for atomic daemon upgrades
 * - Proper SIGCHLD reset in worker processes so command exit codes propagate accurately
 * - Cleared supplementary groups (setgroups) & hardened socket timeouts / CLOEXEC
 *
 * Policy file (/data/misc/aexsu/policy):
 *   0 = Disabled (only uid 0, uid 1000 & AEX OS core apps may invoke for OS management)
 *   1 = ADB & System Only (default: uid 0, uid 1000, uid 2000, AEX OS core apps)
 *   2 = All Apps
 */
#define _GNU_SOURCE
#include <errno.h>
#include <fcntl.h>
#include <grp.h>
#include <signal.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/socket.h>
#include <sys/stat.h>
#include <sys/time.h>
#include <sys/types.h>
#include <sys/un.h>
#include <sys/wait.h>
#include <unistd.h>

#define AEX_SU_VERSION "AEX Root 1.1"
#define SOCK_PATH      "/dev/aexsu.sock"
#define PID_PATH       "/dev/aexsu.pid"
#define POLICY_DIR     "/data/misc/aexsu"
#define POLICY_PATH    "/data/misc/aexsu/policy"
#define PKGS_LIST_PATH "/data/system/packages.list"
#define MAX_CMD_LEN    8192
#define MAX_WORKERS    8

static volatile sig_atomic_t g_active_workers = 0;

static void sigchld_reaper(int sig) {
    (void)sig;
    int saved_errno = errno;
    while (waitpid(-1, NULL, WNOHANG) > 0) {
        if (g_active_workers > 0) g_active_workers--;
    }
    errno = saved_errno;
}

static int read_policy(void) {
    int fd = open(POLICY_PATH, O_RDONLY | O_NOFOLLOW | O_CLOEXEC);
    if (fd < 0) return 1; /* Default: ADB & System Only */
    struct stat st;
    if (fstat(fd, &st) != 0 || !S_ISREG(st.st_mode) || st.st_uid != 0) {
        close(fd);
        return 1;
    }
    FILE *f = fdopen(fd, "r");
    if (!f) {
        close(fd);
        return 1;
    }
    int val = 1;
    if (fscanf(f, "%d", &val) != 1) val = 1;
    fclose(f);
    if (val < 0 || val > 2) val = 1;
    return val;
}

static int is_aex_os_uid(uid_t uid) {
    /* Open with O_NOFOLLOW + fstat() on the open fd to eliminate TOCTOU races */
    int fd = open(PKGS_LIST_PATH, O_RDONLY | O_NOFOLLOW | O_CLOEXEC);
    if (fd < 0) return 0;
    struct stat st;
    if (fstat(fd, &st) != 0 || !S_ISREG(st.st_mode) ||
        (st.st_uid != 0 && st.st_uid != 1000)) {
        close(fd);
        return 0;
    }
    FILE *f = fdopen(fd, "r");
    if (!f) {
        close(fd);
        return 0;
    }

    char line[512];
    int match = 0;
    while (fgets(line, sizeof(line), f)) {
        char pkg[256];
        unsigned int puid = 0;
        int debuggable = 1;
        /* Format: <pkg> <uid> <debuggable> <dataDir> <seinfo> ... */
        if (sscanf(line, "%255s %u %d", pkg, &puid, &debuggable) == 3 &&
            (uid_t)puid == uid && debuggable == 0) {
            if (strcmp(pkg, "com.aex.tv.settings") == 0 ||
                strcmp(pkg, "com.aex.tv.launcher") == 0) {
                match = 1;
                break;
            }
        }
    }
    fclose(f);
    return match;
}

static int is_allowed(uid_t uid) {
    if (uid == (uid_t)-1) return 0;
    if (uid == 0 || uid == 1000) return 1;
    if (is_aex_os_uid(uid)) return 1;

    int policy = read_policy();
    if (policy == 2) return 1;
    if (policy == 1 && uid == 2000) return 1; /* ADB shell */
    return 0;
}

static ssize_t read_full(int fd, void *buf, size_t len) {
    size_t got = 0;
    while (got < len) {
        ssize_t n = read(fd, (char *)buf + got, len - got);
        if (n < 0) {
            if (errno == EINTR) continue;
            return -1;
        }
        if (n == 0) break;
        got += (size_t)n;
    }
    return (ssize_t)got;
}

static ssize_t write_full(int fd, const void *buf, size_t len) {
    size_t sent = 0;
    while (sent < len) {
        ssize_t n = write(fd, (const char *)buf + sent, len - sent);
        if (n < 0) {
            if (errno == EINTR) continue;
            return -1;
        }
        sent += (size_t)n;
    }
    return (ssize_t)sent;
}

static void handle_client(int cfd) {
    /* CRITICAL: Reset SIGCHLD to default so waitpid() retrieves real child exit status */
    signal(SIGCHLD, SIG_DFL);
    signal(SIGPIPE, SIG_IGN);

    /* Apply handshake & send timeouts so stalled peers cannot hang worker processes */
    struct timeval tv;
    tv.tv_sec = 5;
    tv.tv_usec = 0;
    (void)setsockopt(cfd, SOL_SOCKET, SO_RCVTIMEO, &tv, sizeof(tv));
    (void)setsockopt(cfd, SOL_SOCKET, SO_SNDTIMEO, &tv, sizeof(tv));

    struct ucred cred;
    socklen_t clen = sizeof(cred);
    if (getsockopt(cfd, SOL_SOCKET, SO_PEERCRED, &cred, &clen) < 0 ||
        clen != sizeof(cred) || !is_allowed(cred.uid)) {
        int32_t code = 126;
        (void)send(cfd, &code, sizeof(code), MSG_DONTWAIT | MSG_NOSIGNAL);
        close(cfd);
        _exit(126);
    }

    /* Receive 3 stdio FDs via SCM_RIGHTS + 4-byte command length */
    uint32_t cmd_len = 0;
    struct iovec iov = { .iov_base = &cmd_len, .iov_len = sizeof(cmd_len) };
    union {
        char buf[CMSG_SPACE(sizeof(int) * 3)];
        struct cmsghdr align;
    } cmsg_buf;
    memset(&cmsg_buf, 0, sizeof(cmsg_buf));

    struct msghdr msg;
    memset(&msg, 0, sizeof(msg));
    msg.msg_iov = &iov;
    msg.msg_iovlen = 1;
    msg.msg_control = cmsg_buf.buf;
    msg.msg_controllen = sizeof(cmsg_buf.buf);

    ssize_t r;
    do {
        r = recvmsg(cfd, &msg, 0);
    } while (r < 0 && errno == EINTR);

    if (r != (ssize_t)sizeof(cmd_len) || cmd_len > MAX_CMD_LEN ||
        (msg.msg_flags & MSG_CTRUNC)) {
        _exit(126);
    }

    int fds[3] = { -1, -1, -1 };
    for (struct cmsghdr *cm = CMSG_FIRSTHDR(&msg); cm; cm = CMSG_NXTHDR(&msg, cm)) {
        if (cm->cmsg_level == SOL_SOCKET &&
            cm->cmsg_type == SCM_RIGHTS &&
            cm->cmsg_len >= CMSG_LEN(sizeof(int) * 3)) {
            memcpy(fds, CMSG_DATA(cm), sizeof(fds));
            break;
        }
    }
    if (fds[0] < 0 || fds[1] < 0 || fds[2] < 0) {
        for (int i = 0; i < 3; i++) {
            if (fds[i] >= 0) close(fds[i]);
        }
        _exit(126);
    }

    char *cmd = NULL;
    if (cmd_len > 0) {
        cmd = (char *)malloc(cmd_len + 1);
        if (!cmd) _exit(126);
        if (read_full(cfd, cmd, cmd_len) != (ssize_t)cmd_len) {
            free(cmd);
            _exit(126);
        }
        cmd[cmd_len] = '\0';
    }

    /* Clear RCV timeout after handshake (keep SO_SNDTIMEO=5s for final exit-code write) */
    tv.tv_sec = 0;
    tv.tv_usec = 0;
    (void)setsockopt(cfd, SOL_SOCKET, SO_RCVTIMEO, &tv, sizeof(tv));

    if (!is_allowed(cred.uid)) {
        /* Never block writing to untrusted fds[2]; return 126 directly on control socket */
        int32_t code = 126;
        (void)send(cfd, &code, sizeof(code), MSG_DONTWAIT | MSG_NOSIGNAL);
        for (int i = 0; i < 3; i++) close(fds[i]);
        free(cmd);
        close(cfd);
        _exit(126);
    }

    pid_t child = fork();
    if (child == 0) {
        dup2(fds[0], STDIN_FILENO);
        dup2(fds[1], STDOUT_FILENO);
        dup2(fds[2], STDERR_FILENO);
        for (int i = 0; i < 3; i++) {
            if (fds[i] > 2) close(fds[i]);
        }
        close(cfd);

        umask(022);
        setenv("PATH", "/sbin:/vendor/bin:/system/sbin:/system/bin:/system/xbin", 1);
        setenv("HOME", "/", 1);
        setenv("USER", "root", 1);
        setenv("LOGNAME", "root", 1);

        gid_t root_gid = 0;
        (void)setgroups(1, &root_gid);
        if (setgid(0) != 0 || setuid(0) != 0) _exit(126);

        if (cmd && cmd_len > 0) {
            char *argv_sh[] = { "/system/bin/sh", "-c", cmd, NULL };
            execv("/system/bin/sh", argv_sh);
        } else {
            char *argv_sh[] = { "/system/bin/sh", NULL };
            execv("/system/bin/sh", argv_sh);
        }
        _exit(127);
    }

    for (int i = 0; i < 3; i++) close(fds[i]);
    free(cmd);

    int status = 0;
    int32_t exit_code = 1;
    if (child > 0) {
        while (waitpid(child, &status, 0) < 0) {
            if (errno == EINTR) continue;
            break;
        }
        if (WIFEXITED(status)) {
            exit_code = WEXITSTATUS(status);
        } else if (WIFSIGNALED(status)) {
            exit_code = 128 + WTERMSIG(status);
        }
    }
    (void)write_full(cfd, &exit_code, sizeof(exit_code));
    close(cfd);
    _exit(0);
}

static int is_aexsu_process(pid_t pid) {
    char path[64];
    snprintf(path, sizeof(path), "/proc/%d/comm", (int)pid);
    int fd = open(path, O_RDONLY | O_CLOEXEC);
    if (fd < 0) return 0;
    char comm[64];
    ssize_t n = read(fd, comm, sizeof(comm) - 1);
    close(fd);
    if (n <= 0) return 0;
    comm[n] = '\0';
    return (strncmp(comm, "aexsu", 5) == 0);
}

static void stop_existing_daemon(void) {
    int fd = open(PID_PATH, O_RDONLY | O_NOFOLLOW | O_CLOEXEC);
    if (fd < 0) return;
    FILE *pf = fdopen(fd, "r");
    if (!pf) {
        close(fd);
        return;
    }
    int old_pid = 0;
    if (fscanf(pf, "%d", &old_pid) == 1 && old_pid > 1 && old_pid != (int)getpid()) {
        if (is_aexsu_process((pid_t)old_pid) && kill((pid_t)old_pid, SIGTERM) == 0) {
            for (int i = 0; i < 10; i++) {
                usleep(50000);
                if (kill((pid_t)old_pid, 0) != 0) break;
            }
        }
    }
    fclose(pf);
    unlink(PID_PATH);
}

static void write_pid_file(void) {
    int fd = open(PID_PATH, O_WRONLY | O_CREAT | O_TRUNC | O_NOFOLLOW | O_CLOEXEC, 0644);
    if (fd < 0) return;
    char buf[32];
    int n = snprintf(buf, sizeof(buf), "%d\n", (int)getpid());
    if (n > 0) (void)write_full(fd, buf, (size_t)n);
    close(fd);
}

static int run_daemon(int replace_existing) {
    if (geteuid() != 0) {
        fprintf(stderr, "aexsud: must run as root\n");
        return 1;
    }

    umask(022);

    /* Ensure policy directory exists and is owned by root */
    mkdir(POLICY_DIR, 0755);
    chown(POLICY_DIR, 0, 0);
    chmod(POLICY_DIR, 0755);

    if (replace_existing) {
        stop_existing_daemon();
    }

    /* Daemonize cleanly */
    pid_t pid = fork();
    if (pid < 0) return 1;
    if (pid > 0) return 0;
    setsid();

    struct sigaction sa;
    memset(&sa, 0, sizeof(sa));
    sa.sa_handler = sigchld_reaper;
    sigemptyset(&sa.sa_mask);
    sa.sa_flags = SA_RESTART | SA_NOCLDSTOP;
    sigaction(SIGCHLD, &sa, NULL);
    signal(SIGPIPE, SIG_IGN);

    int devnull = open("/dev/null", O_RDWR);
    if (devnull >= 0) {
        dup2(devnull, STDIN_FILENO);
        dup2(devnull, STDOUT_FILENO);
        dup2(devnull, STDERR_FILENO);
        if (devnull > 2) close(devnull);
    }

    unlink(SOCK_PATH);
    int sfd = socket(AF_UNIX, SOCK_STREAM | SOCK_CLOEXEC, 0);
    if (sfd < 0) return 1;

    struct sockaddr_un addr;
    memset(&addr, 0, sizeof(addr));
    addr.sun_family = AF_UNIX;
    strncpy(addr.sun_path, SOCK_PATH, sizeof(addr.sun_path) - 1);

    if (bind(sfd, (struct sockaddr *)&addr, sizeof(addr)) < 0) {
        close(sfd);
        return 1;
    }
    chown(SOCK_PATH, 0, 0);
    chmod(SOCK_PATH, 0666);

    if (listen(sfd, 16) < 0) {
        close(sfd);
        return 1;
    }

    write_pid_file();

    sigset_t chld_mask, prev_mask;
    sigemptyset(&chld_mask);
    sigaddset(&chld_mask, SIGCHLD);

    for (;;) {
        int cfd = accept(sfd, NULL, NULL);
        if (cfd < 0) {
            if (errno == EINTR) continue;
            usleep(50000);
            continue;
        }
        (void)fcntl(cfd, F_SETFD, FD_CLOEXEC);

        /* Pre-fork SO_PEERCRED authorization & worker cap (anti fork-bomb on 1 GB STB) */
        struct ucred cred;
        socklen_t clen = sizeof(cred);
        if (getsockopt(cfd, SOL_SOCKET, SO_PEERCRED, &cred, &clen) < 0 ||
            clen != sizeof(cred) || !is_allowed(cred.uid)) {
            int32_t denied_code = 126;
            (void)send(cfd, &denied_code, sizeof(denied_code), MSG_DONTWAIT | MSG_NOSIGNAL);
            close(cfd);
            continue;
        }

        sigprocmask(SIG_BLOCK, &chld_mask, &prev_mask);
        if (g_active_workers >= MAX_WORKERS) {
            sigprocmask(SIG_SETMASK, &prev_mask, NULL);
            int32_t busy_code = 126;
            (void)send(cfd, &busy_code, sizeof(busy_code), MSG_DONTWAIT | MSG_NOSIGNAL);
            close(cfd);
            continue;
        }

        pid_t worker = fork();
        if (worker == 0) {
            sigprocmask(SIG_SETMASK, &prev_mask, NULL);
            close(sfd);
            handle_client(cfd);
        } else if (worker > 0) {
            g_active_workers++;
        }
        sigprocmask(SIG_SETMASK, &prev_mask, NULL);
        close(cfd);
    }
    return 0;
}

static int run_client(int argc, char **argv) {
    /* Parse standard su args: su [-c cmd] | su 0 [-c] cmd | su root -c cmd */
    char cmd_buf[MAX_CMD_LEN + 1];
    cmd_buf[0] = '\0';
    size_t pos = 0;

    int i = 1;
    if (i < argc && (strcmp(argv[i], "0") == 0 || strcmp(argv[i], "root") == 0 || strcmp(argv[i], "-") == 0)) {
        i++;
    }
    if (i < argc && strcmp(argv[i], "-c") == 0) {
        i++;
    }
    for (; i < argc; i++) {
        size_t alen = strlen(argv[i]);
        if (pos + alen + 2 > MAX_CMD_LEN) {
            fprintf(stderr, "aexsu: command too long (max %d bytes)\n", MAX_CMD_LEN);
            return 1;
        }
        if (pos > 0) cmd_buf[pos++] = ' ';
        memcpy(cmd_buf + pos, argv[i], alen);
        pos += alen;
    }
    cmd_buf[pos] = '\0';

    int sfd = socket(AF_UNIX, SOCK_STREAM | SOCK_CLOEXEC, 0);
    if (sfd < 0) {
        perror("aexsu: socket");
        return 1;
    }

    struct sockaddr_un addr;
    memset(&addr, 0, sizeof(addr));
    addr.sun_family = AF_UNIX;
    strncpy(addr.sun_path, SOCK_PATH, sizeof(addr.sun_path) - 1);

    if (connect(sfd, (struct sockaddr *)&addr, sizeof(addr)) < 0) {
        fprintf(stderr, "aexsu: daemon not running\n");
        close(sfd);
        return 1;
    }

    uint32_t cmd_len = (uint32_t)pos;
    struct iovec iov = { .iov_base = &cmd_len, .iov_len = sizeof(cmd_len) };
    union {
        char buf[CMSG_SPACE(sizeof(int) * 3)];
        struct cmsghdr align;
    } cmsg_buf;
    memset(&cmsg_buf, 0, sizeof(cmsg_buf));

    struct msghdr msg;
    memset(&msg, 0, sizeof(msg));
    msg.msg_iov = &iov;
    msg.msg_iovlen = 1;
    msg.msg_control = cmsg_buf.buf;
    msg.msg_controllen = sizeof(cmsg_buf.buf);

    struct cmsghdr *cm = CMSG_FIRSTHDR(&msg);
    cm->cmsg_level = SOL_SOCKET;
    cm->cmsg_type = SCM_RIGHTS;
    cm->cmsg_len = CMSG_LEN(sizeof(int) * 3);
    int fds[3] = { STDIN_FILENO, STDOUT_FILENO, STDERR_FILENO };
    memcpy(CMSG_DATA(cm), fds, sizeof(fds));

    ssize_t sent;
    do {
        sent = sendmsg(sfd, &msg, 0);
    } while (sent < 0 && errno == EINTR);

    if (sent < 0) {
        perror("aexsu: sendmsg");
        close(sfd);
        return 1;
    }

    if (cmd_len > 0 && write_full(sfd, cmd_buf, cmd_len) != (ssize_t)cmd_len) {
        close(sfd);
        return 1;
    }

    int32_t exit_code = 1;
    if (read_full(sfd, &exit_code, sizeof(exit_code)) != (ssize_t)sizeof(exit_code)) {
        exit_code = 1;
    }
    if (exit_code == 126) {
        fprintf(stderr, "aexsu: permission denied\n");
    }
    close(sfd);
    return (int)exit_code;
}

int main(int argc, char **argv) {
    const char *base = strrchr(argv[0], '/');
    base = base ? base + 1 : argv[0];

    if (strcmp(base, "aexsud") == 0 ||
        (argc > 1 && strcmp(argv[1], "--daemon") == 0)) {
        int replace = 1; /* Always cleanly replace stale daemon instance */
        return run_daemon(replace);
    }
    if (argc > 1 && (strcmp(argv[1], "-v") == 0 || strcmp(argv[1], "--version") == 0)) {
        printf("%s\n", AEX_SU_VERSION);
        return 0;
    }
    return run_client(argc, argv);
}
