SONIQ Lite OS 0.9.0 — application prototype, not flashable firmware.
Based on v0.8.0. Install using Android Studio with same signing key.
Gaming home: Steam Deck, inputs, picture/sound, setup, profile and maintenance.
Five tested optional packages in gaming profile; existing external disables remain external. No automatic package or service changes. Browser Server and Livecap remain running at boot; temporary tests only. Restore all only restores tracked apps. ADB fallback uses factory su syntax. Boot broadcast timing recorded even when automatic HDMI is off; not power-to-picture timing. Existing HDMI logic retained.
No framework patch, no bootloader changes. Build and hardware tests not performed in development environment. Keep v0.8.0 source and backups. To roll back app version, rebuild old source with higher versionCode and same signing key, or uninstall (loses app settings).
