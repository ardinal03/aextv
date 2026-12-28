package com.aex.tv.settings;

import android.app.Activity;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * AEX Settings v2.1 — Surgical Deterministic D-Pad Focus Engine.
 *
 * Eliminates all Android TV focus-jump bugs:
 * 1. Focus Parking View + `isRendering` guard prevents `removeAllViews()` from ever
 *    yanking focus back to `navItems[0]` (Network) during refreshes.
 * 2. Deterministic `dispatchKeyEvent` handles ALL D-pad UP/DOWN/LEFT/RIGHT routing
 *    explicitly between sidebar and right content pane — bypassing erratic FocusFinder.
 * 3. `ScrollView` is non-focusable (`FOCUS_AFTER_DESCENDANTS`) with smooth centered
 *    scrolling so top headers & meters stay cleanly visible.
 */
public class SettingsActivity extends Activity {
    private static final int NAV_COUNT = 5;
    private static final int NAV_ID_BASE = 0x7A0010;
    private static final int CONTENT_ID_BASE = 0x7A1000;

    private int activeIndex = 0;
    private boolean isRendering = false;
    private View focusParkingView;
    private TextView sidebarSubtitle;
    private LinearLayout sidebarList;
    private LinearLayout contentPane;
    private ScrollView contentScroll;
    private final LinearLayout[] navItems = new LinearLayout[NAV_COUNT];
    private final ImageView[] navIcons = new ImageView[NAV_COUNT];
    private final TextView[] navLabels = new TextView[NAV_COUNT];
    private List<View> currentContentRows = new ArrayList<View>();

    private NetworkSection networkSection;
    private DisplaySection displaySection;
    private AppsSection appsSection;
    private SystemSection systemSection;
    private AboutSection aboutSection;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AexStrings.refresh();

        Runnable refreshCurrent = new Runnable() {
            @Override
            public void run() {
                renderActiveSection(false, true);
            }
        };
        Runnable onLangChanged = new Runnable() {
            @Override
            public void run() {
                rebuildSidebarLabels();
                renderActiveSection(false, true);
            }
        };
        Runnable onAsyncRowsUpdated = new Runnable() {
            @Override
            public void run() {
                if (!isFinishing() && !isDestroyed()) {
                    wireContentFocusLocks();
                }
            }
        };

        networkSection = new NetworkSection(this, refreshCurrent, new NetworkSection.Host() {
            @Override public boolean isTabActive() { return activeIndex == 0; }
            @Override public void runFocusSafeSlotUpdate(Runnable updater) { SettingsActivity.this.runFocusSafeSlotUpdate(updater); }
        });
        displaySection = new DisplaySection(this, refreshCurrent);
        appsSection = new AppsSection(this, refreshCurrent, onAsyncRowsUpdated);
        systemSection = new SystemSection(this, refreshCurrent, onLangChanged);
        aboutSection = new AboutSection(this, refreshCurrent);

        setContentView(buildRootLayout());
        renderActiveSection(false, false);

        if (navItems[0] != null) {
            navItems[0].post(new Runnable() {
                @Override public void run() { navItems[0].requestFocus(); }
            });
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (networkSection != null) networkSection.onStart();
    }

    @Override
    protected void onStop() {
        if (networkSection != null) networkSection.onStop();
        super.onStop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        AexStrings.refresh();
        rebuildSidebarLabels();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        boolean isDpad = (code == KeyEvent.KEYCODE_DPAD_UP
                || code == KeyEvent.KEYCODE_DPAD_DOWN
                || code == KeyEvent.KEYCODE_DPAD_LEFT
                || code == KeyEvent.KEYCODE_DPAD_RIGHT);

        if (!isDpad) {
            return super.dispatchKeyEvent(event);
        }

        // Consume ACTION_UP too so Android's ScrollView/FocusFinder never double-moves
        if (event.getAction() != KeyEvent.ACTION_DOWN) {
            return true;
        }

        View cur = getCurrentFocus();
        int navIdx = findSidebarIndex(cur);
        if (navIdx >= 0) {
            return handleSidebarKey(navIdx, code);
        }

        int rowIdx = findContentRowIndex(cur);
        if (rowIdx >= 0) {
            return handleContentKey(rowIdx, code);
        }

        // Fallback if focus somehow drifted (e.g. after external window close)
        if (navItems[activeIndex] != null) {
            navItems[activeIndex].requestFocus();
        }
        return true;
    }

    private boolean handleSidebarKey(int navIdx, int code) {
        if (code == KeyEvent.KEYCODE_DPAD_UP) {
            if (navIdx > 0 && navItems[navIdx - 1] != null) {
                navItems[navIdx - 1].requestFocus();
            }
            return true;
        }
        if (code == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (navIdx < NAV_COUNT - 1 && navItems[navIdx + 1] != null) {
                navItems[navIdx + 1].requestFocus();
            }
            return true;
        }
        if (code == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (!currentContentRows.isEmpty()) {
                focusContentRow(0);
            }
            return true;
        }
        // DPAD_LEFT in sidebar: stay put
        return true;
    }

    private boolean handleContentKey(int rowIdx, int code) {
        if (code == KeyEvent.KEYCODE_DPAD_LEFT) {
            if (navItems[activeIndex] != null) {
                navItems[activeIndex].requestFocus();
            }
            return true;
        }
        if (code == KeyEvent.KEYCODE_DPAD_UP) {
            if (rowIdx > 0) {
                focusContentRow(rowIdx - 1);
            } else {
                contentScroll.smoothScrollTo(0, 0);
            }
            return true;
        }
        if (code == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (rowIdx < currentContentRows.size() - 1) {
                focusContentRow(rowIdx + 1);
            }
            return true;
        }
        // DPAD_RIGHT in content: stay put
        return true;
    }

    private void focusContentRow(int idx) {
        if (idx < 0 || idx >= currentContentRows.size()) return;
        View target = currentContentRows.get(idx);
        if (target == null) return;
        target.requestFocus();
        if (idx == 0) {
            contentScroll.smoothScrollTo(0, 0);
        } else {
            ensureRowVisible(target);
        }
    }

    private void ensureRowVisible(View row) {
        if (contentScroll == null || row == null) return;
        Rect r = new Rect();
        row.getDrawingRect(r);
        try {
            contentScroll.offsetDescendantRectToMyCoords(row, r);
        } catch (Throwable ignored) {
            return;
        }
        int pad = SettingsTheme.dp(this, 48);
        int scrollY = contentScroll.getScrollY();
        int viewH = contentScroll.getHeight();
        if (viewH <= 0) return;

        if (r.top - pad < scrollY) {
            contentScroll.smoothScrollTo(0, Math.max(0, r.top - pad));
        } else if (r.bottom + pad > scrollY + viewH) {
            contentScroll.smoothScrollTo(0, r.bottom + pad - viewH);
        }
    }

    private int findSidebarIndex(View v) {
        if (v == null) return -1;
        for (int i = 0; i < NAV_COUNT; i++) {
            if (navItems[i] == v) return i;
        }
        return -1;
    }

    private int findContentRowIndex(View v) {
        if (v == null) return -1;
        for (int i = 0; i < currentContentRows.size(); i++) {
            if (currentContentRows.get(i) == v) return i;
        }
        return -1;
    }

    @Override
    public void onBackPressed() {
        if (findSidebarIndex(getCurrentFocus()) < 0 && navItems[activeIndex] != null) {
            navItems[activeIndex].requestFocus();
            return;
        }
        super.onBackPressed();
    }

    private View buildRootLayout() {
        FrameLayout root = new FrameLayout(this);
        root.setBackground(SettingsTheme.backdropDrawable());

        // Hidden 1x1 focus-parking view so removeAllViews() NEVER triggers focus jump to sidebar
        focusParkingView = new View(this);
        focusParkingView.setFocusable(true);
        focusParkingView.setFocusableInTouchMode(false);
        root.addView(focusParkingView, new FrameLayout.LayoutParams(1, 1));

        LinearLayout split = new LinearLayout(this);
        split.setOrientation(LinearLayout.HORIZONTAL);

        // Left Sidebar (248dp)
        LinearLayout sidebar = new LinearLayout(this);
        sidebar.setOrientation(LinearLayout.VERTICAL);
        sidebar.setBackgroundColor(SettingsTheme.BG_SIDEBAR);
        int spH = SettingsTheme.dp(this, 22);
        int spV = SettingsTheme.dp(this, 30);
        sidebar.setPadding(spH, spV, spH, spV);

        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.HORIZONTAL);
        brand.setGravity(Gravity.CENTER_VERTICAL);

        TextView aex = new TextView(this);
        aex.setText("AEX");
        aex.setTextColor(SettingsTheme.TEXT_PRIMARY);
        aex.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21);
        aex.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        aex.setLetterSpacing(0.14f);
        brand.addView(aex);

        TextView tv = new TextView(this);
        tv.setText("TV");
        tv.setTextColor(SettingsTheme.BG_BASE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tv.setBackground(SettingsTheme.brandBadge(this));
        tv.setPadding(SettingsTheme.dp(this, 6), SettingsTheme.dp(this, 2),
                SettingsTheme.dp(this, 6), SettingsTheme.dp(this, 2));
        LinearLayout.LayoutParams tvLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tvLp.leftMargin = SettingsTheme.dp(this, 7);
        brand.addView(tv, tvLp);

        sidebar.addView(brand);

        sidebarSubtitle = new TextView(this);
        sidebarSubtitle.setText(AexStrings.t("SETTINGS", "PENGATURAN"));
        sidebarSubtitle.setTextColor(SettingsTheme.TEXT_MUTED);
        sidebarSubtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        sidebarSubtitle.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        sidebarSubtitle.setLetterSpacing(0.16f);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = SettingsTheme.dp(this, 6);
        subLp.bottomMargin = SettingsTheme.dp(this, 26);
        sidebar.addView(sidebarSubtitle, subLp);

        sidebarList = new LinearLayout(this);
        sidebarList.setOrientation(LinearLayout.VERTICAL);
        buildSidebarItems();
        sidebar.addView(sidebarList, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView foot = new TextView(this);
        foot.setText("AEX TV OS 1.0");
        foot.setTextColor(SettingsTheme.TEXT_MUTED);
        foot.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        sidebar.addView(foot);

        split.addView(sidebar, new LinearLayout.LayoutParams(
                SettingsTheme.dp(this, 248), ViewGroup.LayoutParams.MATCH_PARENT));

        View vDiv = new View(this);
        vDiv.setBackgroundColor(SettingsTheme.DIVIDER);
        split.addView(vDiv, new LinearLayout.LayoutParams(
                Math.max(1, SettingsTheme.dp(this, 1)), ViewGroup.LayoutParams.MATCH_PARENT));

        // Right Content Pane — ScrollView MUST NOT steal focus!
        contentScroll = new ScrollView(this);
        contentScroll.setFocusable(false);
        contentScroll.setFocusableInTouchMode(false);
        contentScroll.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        contentScroll.setVerticalScrollBarEnabled(false);
        contentScroll.setClipChildren(false);
        contentScroll.setClipToPadding(false);

        contentPane = new LinearLayout(this);
        contentPane.setOrientation(LinearLayout.VERTICAL);
        contentPane.setClipChildren(false);
        contentPane.setClipToPadding(false);
        int cpH = SettingsTheme.dp(this, 36);
        int cpV = SettingsTheme.dp(this, 30);
        contentPane.setPadding(cpH, cpV, cpH, cpV);

        contentScroll.addView(contentPane, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        split.addView(contentScroll, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        root.addView(split, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return root;
    }

    private String[] getNavTitles() {
        return new String[]{
                AexStrings.t("Network", "Jaringan"),
                AexStrings.t("Display", "Tampilan"),
                AexStrings.t("Apps", "Aplikasi"),
                AexStrings.t("System", "Sistem"),
                AexStrings.t("About", "Tentang")
        };
    }

    private void buildSidebarItems() {
        String[] titles = getNavTitles();
        sidebarList.removeAllViews();

        for (int i = 0; i < NAV_COUNT; i++) {
            final int idx = i;
            final LinearLayout item = new LinearLayout(this);
            item.setId(NAV_ID_BASE + i);
            item.setOrientation(LinearLayout.HORIZONTAL);
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.setFocusable(true);
            item.setFocusableInTouchMode(false);
            item.setClickable(true);
            item.setPadding(SettingsTheme.dp(this, 14), SettingsTheme.dp(this, 12),
                    SettingsTheme.dp(this, 14), SettingsTheme.dp(this, 12));

            ImageView iv = new ImageView(this);
            int iconSz = SettingsTheme.dp(this, 20);
            LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(iconSz, iconSz);
            ivLp.rightMargin = SettingsTheme.dp(this, 14);
            item.addView(iv, ivLp);

            TextView tv = new TextView(this);
            tv.setText(titles[i]);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            item.addView(tv);

            navItems[i] = item;
            navIcons[i] = iv;
            navLabels[i] = tv;

            item.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View v, boolean hasFocus) {
                    if (isRendering) return;
                    if (hasFocus && activeIndex != idx) {
                        activeIndex = idx;
                        renderActiveSection(false, false);
                    }
                    updateNavStyles();
                }
            });

            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (activeIndex != idx) {
                        activeIndex = idx;
                        renderActiveSection(true, false);
                    } else if (!currentContentRows.isEmpty()) {
                        focusContentRow(0);
                    }
                    updateNavStyles();
                }
            });

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = SettingsTheme.dp(this, 6);
            sidebarList.addView(item, lp);
        }
        updateNavStyles();
    }

    private void rebuildSidebarLabels() {
        if (sidebarSubtitle != null) {
            sidebarSubtitle.setText(AexStrings.t("SETTINGS", "PENGATURAN"));
        }
        String[] titles = getNavTitles();
        for (int i = 0; i < NAV_COUNT; i++) {
            if (navLabels[i] != null) navLabels[i].setText(titles[i]);
        }
    }

    private void updateNavStyles() {
        for (int i = 0; i < NAV_COUNT; i++) {
            if (navItems[i] == null) continue;
            boolean focused = navItems[i].isFocused();
            boolean selected = (i == activeIndex);
            navItems[i].setBackground(SettingsTheme.navItemBg(this, selected, focused));
            int fg = focused ? SettingsTheme.TEXT_PRIMARY
                    : (selected ? SettingsTheme.ACCENT_CYAN : SettingsTheme.TEXT_SECONDARY);
            navIcons[i].setImageDrawable(SettingsTheme.navIcon(i, fg));
            navLabels[i].setTextColor(fg);
        }
    }

    private void renderActiveSection(boolean focusFirstChild, boolean preserveContentFocus) {
        if (isFinishing() || isDestroyed() || contentPane == null || isRendering) return;

        isRendering = true;
        try {
            View curFocus = getCurrentFocus();
            int focusedSidebarIdx = findSidebarIndex(curFocus);
            int focusedContentRank = preserveContentFocus ? findContentRowIndex(curFocus) : -1;
            int savedScrollY = preserveContentFocus ? contentScroll.getScrollY() : 0;

            // CRITICAL: Park focus away from contentPane and block sidebar focus BEFORE removeAllViews()
            // so Android never teleports focus to navItems[0] (Network) when views detach!
            sidebarList.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
            if (focusedContentRank >= 0 && focusParkingView != null) {
                focusParkingView.requestFocus();
            }

            contentPane.removeAllViews();

            if (activeIndex == 0) {
                networkSection.render(contentPane);
            } else if (activeIndex == 1) {
                displaySection.render(contentPane);
            } else if (activeIndex == 2) {
                appsSection.render(contentPane);
            } else if (activeIndex == 3) {
                systemSection.render(contentPane);
            } else {
                aboutSection.render(contentPane);
            }

            wireContentFocusLocks();
            sidebarList.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);

            if (focusFirstChild && !currentContentRows.isEmpty()) {
                contentScroll.scrollTo(0, 0);
                currentContentRows.get(0).requestFocus();
            } else if (focusedContentRank >= 0 && !currentContentRows.isEmpty()) {
                int targetIdx = Math.min(focusedContentRank, currentContentRows.size() - 1);
                contentScroll.scrollTo(0, savedScrollY);
                currentContentRows.get(targetIdx).requestFocus();
            } else if (focusedSidebarIdx >= 0 && navItems[activeIndex] != null) {
                contentScroll.scrollTo(0, 0);
                navItems[activeIndex].requestFocus();
            } else {
                contentScroll.scrollTo(0, 0);
            }
        } finally {
            isRendering = false;
            updateNavStyles();
        }
    }

    /** Updates an inner slot (e.g. async Wi-Fi scan list) without EVER losing or jumping focus. */
    void runFocusSafeSlotUpdate(Runnable updater) {
        if (isFinishing() || isDestroyed() || contentPane == null || isRendering) return;
        isRendering = true;
        try {
            View curFocus = getCurrentFocus();
            int focusedSidebarIdx = findSidebarIndex(curFocus);
            int focusedContentRank = findContentRowIndex(curFocus);
            int savedScrollY = contentScroll.getScrollY();

            sidebarList.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
            if (focusedContentRank >= 0 && focusParkingView != null) {
                focusParkingView.requestFocus();
            }

            updater.run();
            wireContentFocusLocks();
            sidebarList.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);

            if (focusedContentRank >= 0 && !currentContentRows.isEmpty()) {
                int targetIdx = Math.min(focusedContentRank, currentContentRows.size() - 1);
                contentScroll.scrollTo(0, savedScrollY);
                currentContentRows.get(targetIdx).requestFocus();
            } else if (focusedSidebarIdx >= 0 && navItems[activeIndex] != null) {
                navItems[activeIndex].requestFocus();
            }
        } finally {
            isRendering = false;
            updateNavStyles();
        }
    }

    private void wireContentFocusLocks() {
        currentContentRows = collectFocusableRows(contentPane);
        int activeNavId = NAV_ID_BASE + activeIndex;

        for (int i = 0; i < currentContentRows.size(); i++) {
            View v = currentContentRows.get(i);
            int id = CONTENT_ID_BASE + i;
            v.setId(id);
            v.setNextFocusLeftId(activeNavId);
            v.setNextFocusRightId(id);
            v.setNextFocusUpId(i == 0 ? id : (CONTENT_ID_BASE + i - 1));
            v.setNextFocusDownId(i == currentContentRows.size() - 1 ? id : (CONTENT_ID_BASE + i + 1));
        }

        int firstRightId = currentContentRows.isEmpty() ? activeNavId : CONTENT_ID_BASE;
        for (int i = 0; i < NAV_COUNT; i++) {
            if (navItems[i] != null) {
                navItems[i].setNextFocusRightId(i == activeIndex ? firstRightId : (NAV_ID_BASE + i));
            }
        }
    }

    private static List<View> collectFocusableRows(ViewGroup parent) {
        List<View> out = new ArrayList<View>();
        if (parent == null) return out;
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE) continue;
            if (child.isFocusable()) {
                out.add(child);
            } else if (child instanceof ViewGroup) {
                out.addAll(collectFocusableRows((ViewGroup) child));
            }
        }
        return out;
    }
}
