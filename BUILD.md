# Build and verify

Use Linux with Java 21, Python 3.10 or later, Bash, curl, unzip and sha256sum. Run commands from the root of this project. The first step downloads pinned compiler tools, the original ViolaTV 1.5.3 bundle and Morphe Desktop 2.7.0.

```sh
bash publish/fetch.sh
bash custom/build.sh
bash custom/test.sh
```

The build checks the inputs against pinned SHA-256 values before execution. The files in custom include the source changes, compiler bindings, patch assembly scripts and tests. The original project in obs has its own Gradle setup. Its release feed is kept as an upstream reference. Use the root scripts here to build ObsidianTV.

The unsigned output is a local development bundle. Test in an isolated source. Keep the trusted key of a signed installation intact.

## Check a downloaded release

Place the downloaded .mpp in dist. Use the repository revision for that release. Install the tools as above.

```sh
file="ObsidianTV-$(cat VERSION).mpp"
(cd dist && sha256sum -c ../SHA256SUMS)
bash publish/bundle verify "dist/$file" morphe-signing.pub
```

## Optional integration check

Run once with Twitch 32.5.0 (3205006) and once with 32.6.0_BETA (13206001). Supply each original ARM64 APKM as original.apkm in turn and keep separate output files. These commands produce an unsigned ARM64 test APK and inspect the compiled integration. Keep the APK, inputs, test report and user logs out of the repository.

```sh
file="ObsidianTV-$(cat VERSION).mpp"
java -Xmx5300m -jar desktop.jar patch -p "$file" --unsigned --striplibs=arm64-v8a -r test.json -o test.apk original.apkm
python3 -B custom/phone_check.py original.apkm test.apk test.json
```

These checks do not exercise Android installation, the real share sheet or a live Twitch stream.

## Maintaining a release

Update VERSION, the release history and README for each new patch. Build and run the tests first. Sign with the existing project key, stored outside the checkout. Never commit, upload or paste the private key into an issue or message.

```sh
bash publish/stage.sh /private/path/to/morphe-signing.key
```

Staging verifies the signer against morphe-signing.pub, runs the sharing checks, writes the root metadata, prepares release notes and hashes the signed bundle. Review the generated changes. Tag the exact source used. Attach the signed .mpp and checksums with the matching source to the corresponding GitHub release. Keep the public repository on main and verify that the download URL in patches-bundle.json returns that .mpp.

Forks should change the owner and links, use distinct branding and generate their own key with the key subcommand in publish/bundle. Keep new private keys in a private, backed-up location. Never substitute a new signer for an existing release.
