SONIQ Lite OS 0.13.1 (versionCode 28)
Update using the existing signing key. Existing redirect preference is retained.
System / recovery > Launcher transition > HOME redirect > Two-way HOME.
Two-way mode defaults OFF. Enable after confirming the HDMI input in Gaming setup.
From the main Lite OS home, HOME should return to native TV if the configured HDMI is already selected. Otherwise normal redirect is retained. No input changes in receiver.
Allow at least 3 seconds between HOME presses (existing 2.5 second debounce).
Explicit navigation cancels pending redirects. Existing 900 ms delay retained.
No changes to BootReceiver, manifest, firmware or factory launcher. No new polling.
Test cold boot persistence, two-way toggle, original home, settings, audio and rollback.
Limitations: vendor broadcast timing and foreground detection are hardware dependent; exported broadcast is not authenticated. Not compiled or hardware tested here.
