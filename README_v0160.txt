Native HOME Edition 0.16.0 (versionCode 34)
Upgrade in place using the same signing key. Do not uninstall 0.15.1.
Existing HOME preference is external; verify it after upgrade with HomeConfig status.
System / recovery > Launcher transition > Hardware independence > Independent startup > Enable persistent.
Requires native HOME resolution, confirmed HDMI and auto startup enabled. Default remains opt-in.
Persistent mode reuses the tested BOOT_COMPLETED path and existing boot-ID duplicate guard; no early activity-triggered startup added. Legacy redirect is suppressed when native HOME resolves to Lite OS. Factory packages and Guard unchanged.
Arm Guard conditional watchdog before each test reboot. Verify picture/audio, HOME, ADB, and startup timing. Guard acknowledgement is not proof of picture. If persistent mode fails, disable it and use the one-shot or manual HDMI path. HomeConfig clear removes the external preference if needed. No factory component disabling.
Source only; Android compilation and TV runtime testing pending.
