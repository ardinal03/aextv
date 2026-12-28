#!/bin/bash
set -e
ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
cp "$ROOT_DIR/tools/aml-flash-tool/rules/70-persistent-usb-ubuntu14.rules" /etc/udev/rules.d/
udevadm control --reload-rules
for dev in /dev/bus/usb/*/*; do
    :
done
BUSDEV=$(lsusb -d 1b8e:c003 | awk '{gsub(":","",$4); print "/dev/bus/usb/"$2"/"$4}')
if [ -n "$BUSDEV" ] && [ -e "$BUSDEV" ]; then
    chmod 666 "$BUSDEV"
    echo "Permission 666 set on $BUSDEV"
fi
"$ROOT_DIR/tools/aml-flash-tool/tools/linux-x86/update" identify || true
