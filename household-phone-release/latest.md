# household-phone-release: cancelled

- commit: 12d980123ad25312166800e78152ae42249c7f9e
- ref: main
- run: https://github.com/plentysoftware/plenty-talk/actions/runs/47551409997
- time: 2026-12-05T18:04:50Z

## Errors
```
```
## End of the log
```
Type-safe project accessors is an incubating feature.

> Configure project :app
WARNING: The option setting 'android.enableJetifier=true' is deprecated.
The current default is 'false'.
It will be removed in version 10.0 of the Android Gradle plugin.
Add android.sync.suppressAgpWarnings=UNSUPPORTED_PROJECT_OPTION_USE to the gradle.properties file to suppress this warning.
Warning: No signing config found. Build will be unsigned.

> Configure project :plenty-apps:commons
WARNING: The option setting 'android.enableJetifier=true' is deprecated.
The current default is 'false'.
It will be removed in version 10.0 of the Android Gradle plugin.
Add android.sync.suppressAgpWarnings=UNSUPPORTED_PROJECT_OPTION_USE to the gradle.properties file to suppress this warning.

> Task :app:preBuild UP-TO-DATE
> Task :plenty-apps:commons:preBuild UP-TO-DATE
> Task :app:preFossPhoneReleaseBuild UP-TO-DATE
> Task :plenty-apps:commons:preReleaseBuild UP-TO-DATE
> Task :plenty-apps:commons:mergeReleaseJniLibFolders
> Task :app:mergeFossPhoneReleaseJniLibFolders
> Task :contacts:preBuild UP-TO-DATE
> Task :contacts:preReleaseBuild UP-TO-DATE
> Task :plenty-apps:commons:mergeReleaseNativeLibs NO-SOURCE
> Task :contacts:mergeReleaseJniLibFolders
> Task :contacts:mergeReleaseNativeLibs NO-SOURCE
> Task :contacts:copyReleaseJniLibsProjectOnly
> Task :plenty-apps:commons:copyReleaseJniLibsProjectOnly
> Task :contacts:dataBindingMergeDependencyArtifactsRelease
> Task :plenty-apps:commons:dataBindingMergeDependencyArtifactsRelease
> Task :contacts:generateReleaseResources
> Task :plenty-apps:commons:generateReleaseResources
> Task :app:mergeFossPhoneReleaseNativeLibs
> Task :contacts:packageReleaseResources
> Task :contacts:generateReleaseBuildConfig
> Task :contacts:processReleaseNavigationResources

> Task :app:stripFossPhoneReleaseDebugSymbols
Unable to strip the following libraries, packaging them as they are: libandroidx.graphics.path.so. Run with --info option to learn more.

> Task :plenty-apps:commons:packageReleaseResources
> Task :plenty-apps:commons:processReleaseNavigationResources
> Task :app:extractFossPhoneReleaseNativeSymbolTables
> Task :app:mergeFossPhoneReleaseNativeDebugMetadata NO-SOURCE
> Task :contacts:javaPreCompileRelease
> Task :contacts:parseReleaseLocalResources
> Task :app:checkFossPhoneReleaseDuplicateClasses
> Task :plenty-apps:commons:extractReleaseSupportedLocales
> Task :plenty-apps:commons:prepareReleaseArtProfile
> Task :app:dataBindingMergeDependencyArtifactsFossPhoneRelease
> Task :plenty-apps:commons:javaPreCompileRelease
> Task :plenty-apps:commons:writeReleaseAarMetadata
> Task :plenty-apps:commons:extractDeepLinksRelease
> Task :app:extractFossPhoneReleaseSupportedLocales
> Task :plenty-apps:commons:mapReleaseSourceSetPaths
> Task :app:mapFossPhoneReleaseSourceSetPaths
> Task :contacts:extractReleaseSupportedLocales
> Task :plenty-apps:commons:generateReleaseAssets UP-TO-DATE
> Task :app:generateFossPhoneReleaseLocaleConfig
> Task :plenty-apps:commons:mergeReleaseAssets
> Task :app:generateFossPhoneReleaseResources

> Task :plenty-apps:commons:processReleaseManifest
/home/runner/work/plenty-talk/plenty-talk/plenty-apps/commons/src/main/AndroidManifest.xml:55:5-57:31 Warning:
	uses-permission#android.permission.USE_BIOMETRIC was tagged at AndroidManifest.xml:55 to remove other declarations but no other declaration present
/home/runner/work/plenty-talk/plenty-talk/plenty-apps/commons/src/main/AndroidManifest.xml:59:5-61:31 Warning:
	uses-permission#${applicationId}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION was tagged at AndroidManifest.xml:59 to remove other declarations but no other declaration present
/home/runner/work/plenty-talk/plenty-talk/plenty-apps/commons/src/main/AndroidManifest.xml:64:5-66:31 Warning:
	uses-permission#com.samsung.android.providers.context.permission.WRITE_USE_APP_FEATURE_SURVEY was tagged at AndroidManifest.xml:64 to remove other declarations but no other declaration present
/home/runner/work/plenty-talk/plenty-talk/plenty-apps/commons/src/main/AndroidManifest.xml:93:9-96:57 Warning:
	activity#com.journeyapps.barcodescanner.CaptureActivity@android:screenOrientation was tagged at AndroidManifest.xml:93 to replace other declarations but no other declaration present

> Task :plenty-apps:commons:parseReleaseLocalResources
> Task :plenty-apps:commons:compileReleaseLibraryResources
> Task :plenty-apps:commons:dataBindingGenBaseClassesRelease
> Task :plenty-apps:commons:generateReleaseRFile
> Task :contacts:dataBindingGenBaseClassesRelease
> Task :contacts:generateReleaseRFile
> Task :app:generateFossPhoneReleaseBuildConfig
> Task :app:packageFossPhoneReleaseResources
> Task :app:processFossPhoneReleaseNavigationResources
> Task :app:mergeFossPhoneReleaseResources
> Task :app:javaPreCompileFossPhoneRelease
> Task :contacts:prepareReleaseArtProfile
> Task :app:parseFossPhoneReleaseLocalResources
> Task :app:dataBindingGenBaseClassesFossPhoneRelease
> Task :app:mergeFossPhoneReleaseArtProfile
> Task :contacts:writeReleaseAarMetadata
> Task :app:compileFossPhoneReleaseNavigationResources
> Task :app:generateFossPhoneReleaseRFile
> Task :app:createFossPhoneReleaseCompatibleScreenManifests
> Task :app:extractDeepLinksFossPhoneRelease
> Task :contacts:extractDeepLinksRelease
> Task :app:checkFossPhoneReleaseAarMetadata
> Task :contacts:mapReleaseSourceSetPaths
> Task :app:extractProguardFiles
> Task :app:mergeFossPhoneReleaseStartupProfile
> Task :app:generateFossPhoneReleaseAssets UP-TO-DATE
> Task :contacts:generateReleaseAssets UP-TO-DATE
> Task :contacts:mergeReleaseAssets
> Task :contacts:compileReleaseLibraryResources

> Task :contacts:processReleaseManifest
/home/runner/work/plenty-talk/plenty-talk/contacts/src/main/AndroidManifest.xml:18:5-20:31 Warning:
	uses-permission#android.permission.USE_FINGERPRINT was tagged at AndroidManifest.xml:18 to remove other declarations but no other declaration present

> Task :app:mergeFossPhoneReleaseAssets

> Task :app:processFossPhoneReleaseMainManifest
/home/runner/work/plenty-talk/plenty-talk/app/src/main/AndroidManifest.xml Warning:
	uses-permission#com.samsung.android.providers.context.permission.WRITE_USE_APP_FEATURE_SURVEY was tagged at AndroidManifest.xml:0 to remove other declarations but no other declaration present

> Task :app:processFossPhoneReleaseManifest
> Task :app:compressFossPhoneReleaseAssets
> Task :app:extractFossPhoneReleaseVersionControlInfo
> Task :app:processFossPhoneReleaseManifestForPackage
> Task :app:writeFossPhoneReleaseAppMetadata
> Task :app:writeFossPhoneReleaseSigningConfigVersions
> Task :app:processFossPhoneReleaseResources
> Task :plenty-apps:commons:kspReleaseKotlin
```
