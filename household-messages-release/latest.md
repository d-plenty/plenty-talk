# household-messages-release: cancelled

- commit: 12d980123ad25312166800e78152ae42249c7f9e
- ref: main
- run: https://github.com/plentysoftware/plenty-talk/actions/runs/47551409997
- time: 2026-12-05T18:04:47Z

## Errors
```
```
## End of the log
```
> Task :contacts:mergeReleaseNativeLibs NO-SOURCE
> Task :messages:preBuild UP-TO-DATE
> Task :messages:preReleaseBuild UP-TO-DATE
> Task :plenty-apps:commons:copyReleaseJniLibsProjectOnly
> Task :contacts:copyReleaseJniLibsProjectOnly
> Task :messages:mergeReleaseJniLibFolders
> Task :messages:mergeReleaseNativeLibs NO-SOURCE
> Task :messages:copyReleaseJniLibsProjectOnly
> Task :plenty-apps:commons:dataBindingMergeDependencyArtifactsRelease
> Task :contacts:dataBindingMergeDependencyArtifactsRelease
> Task :contacts:generateReleaseResources
> Task :plenty-apps:commons:generateReleaseResources
> Task :contacts:packageReleaseResources
> Task :contacts:generateReleaseBuildConfig
> Task :contacts:processReleaseNavigationResources
> Task :plenty-apps:commons:packageReleaseResources
> Task :plenty-apps:commons:processReleaseNavigationResources
> Task :contacts:parseReleaseLocalResources
> Task :plenty-apps:commons:parseReleaseLocalResources
> Task :plenty-apps:commons:javaPreCompileRelease
> Task :plenty-apps:commons:dataBindingGenBaseClassesRelease
> Task :app:mergeFossMessagesReleaseNativeLibs
> Task :plenty-apps:commons:extractReleaseSupportedLocales
> Task :plenty-apps:commons:prepareReleaseArtProfile
> Task :contacts:javaPreCompileRelease
> Task :plenty-apps:commons:writeReleaseAarMetadata
> Task :plenty-apps:commons:extractDeepLinksRelease
> Task :plenty-apps:commons:generateReleaseRFile
> Task :messages:dataBindingMergeDependencyArtifactsRelease

> Task :app:stripFossMessagesReleaseDebugSymbols
Unable to strip the following libraries, packaging them as they are: libandroidx.graphics.path.so. Run with --info option to learn more.

> Task :plenty-apps:commons:processReleaseManifest
/home/runner/work/plenty-talk/plenty-talk/plenty-apps/commons/src/main/AndroidManifest.xml:55:5-57:31 Warning:
	uses-permission#android.permission.USE_BIOMETRIC was tagged at AndroidManifest.xml:55 to remove other declarations but no other declaration present
/home/runner/work/plenty-talk/plenty-talk/plenty-apps/commons/src/main/AndroidManifest.xml:59:5-61:31 Warning:
	uses-permission#${applicationId}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION was tagged at AndroidManifest.xml:59 to remove other declarations but no other declaration present
/home/runner/work/plenty-talk/plenty-talk/plenty-apps/commons/src/main/AndroidManifest.xml:64:5-66:31 Warning:
	uses-permission#com.samsung.android.providers.context.permission.WRITE_USE_APP_FEATURE_SURVEY was tagged at AndroidManifest.xml:64 to remove other declarations but no other declaration present
/home/runner/work/plenty-talk/plenty-talk/plenty-apps/commons/src/main/AndroidManifest.xml:93:9-96:57 Warning:
	activity#com.journeyapps.barcodescanner.CaptureActivity@android:screenOrientation was tagged at AndroidManifest.xml:93 to replace other declarations but no other declaration present

> Task :contacts:dataBindingGenBaseClassesRelease
> Task :app:extractFossMessagesReleaseNativeSymbolTables
> Task :messages:generateReleaseResources
> Task :app:mergeFossMessagesReleaseNativeDebugMetadata NO-SOURCE
> Task :plenty-apps:commons:mapReleaseSourceSetPaths
> Task :plenty-apps:commons:generateReleaseAssets UP-TO-DATE
> Task :plenty-apps:commons:mergeReleaseAssets
> Task :messages:packageReleaseResources
> Task :messages:dataBindingGenBaseClassesRelease
> Task :messages:generateReleaseBuildConfig
> Task :messages:processReleaseNavigationResources
> Task :plenty-apps:commons:compileReleaseLibraryResources
> Task :messages:parseReleaseLocalResources
> Task :messages:javaPreCompileRelease
> Task :contacts:generateReleaseRFile
> Task :app:checkFossMessagesReleaseDuplicateClasses
> Task :app:dataBindingMergeDependencyArtifactsFossMessagesRelease
> Task :app:extractFossMessagesReleaseSupportedLocales
> Task :app:mapFossMessagesReleaseSourceSetPaths
> Task :contacts:extractReleaseSupportedLocales
> Task :messages:extractReleaseSupportedLocales
> Task :messages:generateReleaseRFile
> Task :app:generateFossMessagesReleaseResources
> Task :app:generateFossMessagesReleaseLocaleConfig
> Task :app:generateFossMessagesReleaseBuildConfig
> Task :app:packageFossMessagesReleaseResources
> Task :app:processFossMessagesReleaseNavigationResources
> Task :app:parseFossMessagesReleaseLocalResources
> Task :app:javaPreCompileFossMessagesRelease
> Task :contacts:prepareReleaseArtProfile
> Task :messages:prepareReleaseArtProfile
> Task :app:generateFossMessagesReleaseRFile
> Task :app:mergeFossMessagesReleaseArtProfile
> Task :contacts:writeReleaseAarMetadata
> Task :messages:writeReleaseAarMetadata
> Task :app:compileFossMessagesReleaseNavigationResources
> Task :app:checkFossMessagesReleaseAarMetadata
> Task :app:createFossMessagesReleaseCompatibleScreenManifests
> Task :app:extractDeepLinksFossMessagesRelease
> Task :contacts:extractDeepLinksRelease
> Task :messages:extractDeepLinksRelease
> Task :contacts:mapReleaseSourceSetPaths

> Task :contacts:processReleaseManifest
/home/runner/work/plenty-talk/plenty-talk/contacts/src/main/AndroidManifest.xml:18:5-20:31 Warning:
	uses-permission#android.permission.USE_FINGERPRINT was tagged at AndroidManifest.xml:18 to remove other declarations but no other declaration present

> Task :messages:processReleaseManifest
/home/runner/work/plenty-talk/plenty-talk/messages/src/main/AndroidManifest.xml:21:5-23:31 Warning:
	uses-permission#android.permission.USE_BIOMETRIC was tagged at AndroidManifest.xml:21 to remove other declarations but no other declaration present

> Task :messages:mapReleaseSourceSetPaths
> Task :app:mergeFossMessagesReleaseResources
> Task :contacts:compileReleaseLibraryResources

> Task :app:processFossMessagesReleaseMainManifest
/home/runner/work/plenty-talk/plenty-talk/app/src/messages/AndroidManifest.xml Warning:
	uses-permission#com.samsung.android.providers.context.permission.WRITE_USE_APP_FEATURE_SURVEY was tagged at AndroidManifest.xml:0 to remove other declarations but no other declaration present

> Task :app:dataBindingGenBaseClassesFossMessagesRelease
> Task :app:processFossMessagesReleaseManifest
> Task :app:extractProguardFiles
> Task :app:mergeFossMessagesReleaseStartupProfile
> Task :app:generateFossMessagesReleaseAssets UP-TO-DATE
> Task :contacts:generateReleaseAssets UP-TO-DATE
> Task :contacts:mergeReleaseAssets
> Task :messages:generateReleaseAssets UP-TO-DATE
> Task :messages:mergeReleaseAssets
> Task :app:processFossMessagesReleaseManifestForPackage
> Task :messages:compileReleaseLibraryResources
> Task :app:mergeFossMessagesReleaseAssets
> Task :app:compressFossMessagesReleaseAssets
> Task :app:extractFossMessagesReleaseVersionControlInfo
> Task :app:writeFossMessagesReleaseAppMetadata
> Task :app:writeFossMessagesReleaseSigningConfigVersions
> Task :app:processFossMessagesReleaseResources
> Task :plenty-apps:commons:kspReleaseKotlin
```
