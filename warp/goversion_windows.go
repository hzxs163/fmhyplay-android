//go:build windows && !go1.27

package main

// The Windows build of this helper (AnantPlay for Windows puts it in the APK as lib/x86_64/libwarp.so) needs Go 1.27 or
// later. Built with Go 1.26.0 it never hears WARP's answer to its WireGuard handshake on Windows: every endpoint times out
// and WARP stays off, while the same source built with Go 1.27.4 connects in under a second, on the same PC, account
// and endpoints (checked on Windows 11, 2026-11-30). So an older Go stops the build here instead of shipping a helper
// that cannot connect. Android and Mac builds are not affected by this file.
var _ = windowsHelperNeedsGo127OrLater
