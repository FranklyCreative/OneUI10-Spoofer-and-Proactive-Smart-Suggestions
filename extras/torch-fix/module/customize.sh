#!/system/bin/sh
# The patched XML is built at boot by post-fs-data.sh from the device's own
# camera-feature.xml, and is kept outside system/ so KernelSU will not
# magic-mount it.
set_perm $MODPATH/post-fs-data.sh 0 0 0755
