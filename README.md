# PlainAge 0.2 | Android 11+ research preview

Android and Node code under MIT. WordPress plugin under GPL-2.0-or-later. No account, network permission or analytics. The supplied APK simulates issuance with a deliberately public test key. Anyone can mint these passes. Never use the demo to gate real content.

## What you can test

- **Android wallet** · Consent, Android screen lock, AES-GCM storage and one-use signed test answers for 16+, 18+ and 21+.
- **Offline camera** · Choose Try a document scan. Use [the fictional sample](tests/sample.html) on a second screen. Select Other photo ID. The app reads labelled numeric dates, field 3 on UK licence samples or a TD3 passport lower line. Passport checksums detect some transcription errors. The year uses the most recent matching century. Layouts and OCR accuracy vary. The app ignores expiry for this reading exercise.
- **Optional selfie** · Manual side-by-side comparison. No automatic matching, liveness, NFC or document authentication. The reader never creates a pass. The separate wallet uses simulated or externally issued credentials.
- **Website** · [Node verifier](site/verify.mjs) and [WordPress / WooCommerce guide](wordpress/plainage/README.md). The site gets a signed positive assertion, expiry and ephemeral key. Missing proof means unknown.
- **Next work** · Test on physical devices, modernise the OCR engine, validate issuer and holder binding, evaluate NFC and independently tested biometric options, review privacy and obtain independent security review before any live use.

Camera permission is optional. No image or OCR text is intentionally written to storage or sent over the network. Scan results are visible until cleared or the scan activity stops. Clearing drops references without guaranteed immediate memory erasure. The OCR language model is stored locally as non-personal app data. Use fictional samples only. The legacy tess-two native libraries may be incompatible with 16 KB page devices. See [third-party notes](THIRD_PARTY.md).

## Try on a phone

1. Set a screen lock. Install the preview and choose a fictional 16+, 18+ or 21+ pass.
2. Tap **Try a private check**. Approve with a strong biometric or the device credential. The local test verifies a signature without contacting a site or spending a pass.
3. Try cancelling. Delete the pass to test another threshold. Each batch holds four independent keys and expires at UTC midnight on the seventh following calendar day.
4. For web tests, use a default Android browser supporting Chrome intent links, outside private mode. Visit the test origin below, tap Open PlainAge and check the full recipient domain before unlocking. Decline should return without a proof. Approve should open a browser result and consume one key even if delivery fails. A different threshold should give no proof. Retry after two minutes to test expiry.

## Website example

Use Node 22+ and a dedicated HTTPS hostname with no redirects. No npm dependencies. From this directory run

    bash tests/check.sh  # also needs PHP 8.1+ with OpenSSL and a JDK
    ORIGIN=https://age.example.org AGE=18 node site/server.mjs

Replace age.example.org with your hostname. Reverse proxy the complete origin to 127.0.0.1 port 3000. For an isolated container set BIND=0.0.0.0 behind the TLS proxy. Only expose the HTTP server, never the project directory. No third-party scripts, body logging, redirect rules or analytics on the return page. The example is local code and has no hosted endpoint.

Use site/verify.mjs on the backend. start() creates a random session ID for an HttpOnly cookie and a separate random challenge. The intent path carries the recipient hostname, threshold and challenge. The app authenticates before signing and hands a proof to the browser in an HTTPS fragment. The return script clears it and posts to the same origin. accept() checks the issuer, threshold, expiry, public key, origin, session and signature. Consume the result on the server. The example only displays it. False means no valid proof, never a conclusion that someone is underage.

## Build and sign

Linux, JDK 17 or 21, Android SDK platform 35 and build tools 35.0.0, zip, OpenSSL. Set ANDROID_HOME and use your own private signing key. The source excludes the APK signing key. The build generates a disposable demo issuer locally. The supplied demo-public.pem matches the distributed preview. To verify your own build use ISSUER_PUBLIC="$PWD/site/local-demo.pem" when starting the Node server. The demo secret is embedded in each test APK and must never be trusted. Downloads require curl, unzip and sha256sum.

    export KS="$HOME/plainage.p12"
    keytool -genkeypair -alias app -keystore "$KS" -keyalg RSA -keysize 3072 -validity 9000
    read -rs PASS && export PASS
    bash build.sh

Set ECJ to an absolute Eclipse compiler jar path to substitute ECJ for javac. Preview built with ECJ 3.39.0. Keep keys outside the source tree. Rebuilds using different signing certificates require uninstalling first, which deletes local data.

## Independent issuer pilot

Use a separate installation and fresh keys. The pilot uses the same package name. Uninstall the demo first. Set ISSUER_PUBLIC at both build and server runtime. A pilot build strips the demo signing secret. Never mix trust roots.

    umask 077
    openssl genpkey -algorithm EC -pkeyopt ec_paramgen_curve:P-256 -out "$HOME/issuer.pem"
    openssl pkey -in "$HOME/issuer.pem" -pubout -out "$HOME/issuer-public.pem"
    export ISSUER_PUBLIC="$HOME/issuer-public.pem"
    bash build.sh
    ORIGIN=https://age.example.org AGE=18 node site/server.mjs

Keep issuer.pem exclusively with the issuer. Distribute only issuer-public.pem to builders and websites. On the phone prepare enrolment and export the public request to a local folder. In a supervised pilot the operator must establish the person's eligibility and check that the request belongs to the presenter. This software does neither. Only after those checks, on the issuer machine run

    ISSUER_PRIVATE="$HOME/issuer.pem" node site/issue.mjs age-request.txt 18 --age-checked > passes.txt

Transfer passes.txt privately and import it. The phone checks the issuer signature and match to local keys. Delete the external files. Exported files are plaintext, contain public keys or signed assertions and can correlate uses. They are outside app storage. Avoid cloud file providers.

## Privacy and limitations

* Android Keystore holds the AES-256 key and four P-256 signing keys. AES-GCM encrypts the wallet with a fresh IV on each write. The app disables backup and screenshots and keeps no check history. Android may retain metadata. The displayed threshold and remaining count are visible on an unlocked phone. Keys require authentication to sign, not to display this summary. Anyone with an enrolled biometric or the PIN can approve.
* The only age claim is meeting the requested threshold. The verifier also sees an expiry day, a one-use public key and two signatures. Browser IP, cookies and normal metadata remain visible. Browsers or other URL handlers can see the fragment. The issuer can correlate tickets if it keeps records. Multiple requests can narrow a range. No guarantee of anonymity.
* PA0 signs UTF-8 strings. The issuer signs PA0.threshold.expiryUtcDay.spki. The holder signs that string plus a dot and issuer signature, a pipe, HTTPS origin, a pipe and the challenge. Both signatures use SHA-256 ECDSA DER. Binary fields use unpadded base64url. This is an experimental protocol.
* A custom scheme cannot authenticate the initiating website. Beware phishing, relayed requests, shared phones, malicious handlers and modified clients. A site can verify a signature but cannot independently establish hardware binding, who enrolled or who unlocked. No automatic parental controls or Apple integration.
* Before real deployment address issuer assurance, possession and identity binding, authenticated browser handoff, key attestation where appropriate, revocation, audit, accessibility, abuse controls and legal review. Replace process-local replay state with atomic shared storage and enforce access server-side. No regulatory certification. No device or emulator testing performed.
