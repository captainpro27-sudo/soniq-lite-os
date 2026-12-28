1.1.0 / version code 43: manual connectivity and release metadata check only.
System / recovery > Software update > Test HTTPS.
Configure repository as owner/repository for a public GitHub repository.
Publish a non-draft, non-prerelease GitHub release with a line in its description:
SONIQ_VERSION_CODE: 44
The checker compares this number to 43. No APK downloads, installation, automatic checks, or trust of APK metadata are implemented yet.
Default platform TLS and certificate verification are retained; no insecure fallback.
