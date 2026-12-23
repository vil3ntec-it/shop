# Daily Shop platform parity

Apply feature additions, behavior changes, bug fixes, and removals to the Daily Shop management app on Android, iPhone, and desktop (Windows, macOS, and Linux). Check the normal entry point on each platform, including any separate desktop screens. Reuse shared code where it fits. Keep platform-specific controls and integrations consistent with the same user-facing behavior.

Verify affected flows on all three platforms. Record build, test, and release status per platform. State where verification is still pending before reporting a change as complete.

## Coordinated KARMOD3 updates

Every management app update must target Android (including preview), iPhone and desktop (Windows, both Mac architectures and Linux) together. Even a change specific to one device must build all of them from the same main commit with the same public version from core/shop-version.sh. Preserve platform-specific build counters and compatibility feed numbers.

If the Android distribution key is local only, run tools/security/stage-android.ps1 on the owner's Windows signing computer from the clean reviewed main checkout, passing -Revision <full SHA> -Version <core/shop-version.sh result> -OutputDirectory <outside checkout> as soon as the two main push runs exist. Use the existing local signing environment and a compatible Gradle. The workflows wait up to 105 minutes for these two signed files and validate them before the common gate. Retry failed jobs together after a timeout. Never transfer the private key or publish verification builds.

Verify each published update. A build, simulator test or skipped upload alone does not establish delivery. Report missing signing credentials, pending Apple distribution and any partial publication explicitly. Preserve owner-only stable promotion.

## Daily Shop merge and deployment

The project owner has given standing authorization to complete routine delivery for requested changes. Open or update the pull request, monitor the applicable checks, fix failures within scope, and squash-merge to `main` once the checks pass, without waiting for another confirmation. Follow the repository's release and deployment workflows for the affected app or service, including any staging steps, and verify the resulting build, deployment, or published version.

Use [the stable release runbook](docs/RELEASE-STABLE-fa.md) and the relevant service instructions for production. Before promoting a release, verify the documented prerequisites, including the tested commit and staged rollout where required. If a required check, access, credential, or rollout prerequisite blocks delivery, report the exact blocker and the current release status per platform.
