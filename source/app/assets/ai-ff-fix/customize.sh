#!/system/bin/sh
# The patched XML is built at boot by post-fs-data.sh from the device's own
# /system/etc/floating_feature.xml, and is kept outside system/ so KernelSU
# will not magic-mount it.
set_perm $MODPATH/post-fs-data.sh 0 0 0755
