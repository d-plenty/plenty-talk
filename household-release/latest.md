# household-release: cancelled

- commit: 12d980123ad25312166800e78152ae42249c7f9e
- ref: main
- run: https://github.com/plentysoftware/plenty-talk/actions/runs/47551409997
- time: 2026-12-05T18:04:47Z

## Errors
```
```
## End of the log
```
> Task :messages:preBuild UP-TO-DATE
> Task :messages:preReleaseBuild UP-TO-DATE
> Task :plenty-apps:commons:copyReleaseJniLibsProjectOnly
> Task :contacts:copyReleaseJniLibsProjectOnly
> Task :messages:mergeReleaseJniLibFolders
> Task :messages:mergeReleaseNativeLibs NO-SOURCE
> Task :messages:copyReleaseJniLibsProjectOnly
> Task :plenty-apps:commons:dataBindingMergeDependencyArtifactsRelease
> Task :contacts:dataBindingMergeDependencyArtifactsRelease
> Task :plenty-apps:commons:generateReleaseResources
> Task :app:mergeFossTalkReleaseNativeLibs
> Task :contacts:generateReleaseResources

> Task :app:stripFossTalkReleaseDebugSymbols
Unable to strip the following libraries, packaging them as they are: libandroidx.graphics.path.so. Run with --info option to learn more.

> Task :contacts:packageReleaseResources
> Task :contacts:generateReleaseBuildConfig
> Task :app:extractFossTalkReleaseNativeSymbolTables
> Task :contacts:processReleaseNavigationResources
> Task :app:mergeFossTalkReleaseNativeDebugMetadata NO-SOURCE
> Task :plenty-apps:commons:packageReleaseResources
> Task :plenty-apps:commons:processReleaseNavigationResources
> Task :contacts:javaPreCompileRelease
> Task :messages:dataBindingMergeDependencyArtifactsRelease
> Task :plenty-apps:commons:javaPreCompileRelease
> Task :plenty-apps:commons:extractReleaseSupportedLocales
> Task :plenty-apps:commons:prepareReleaseArtProfile
> Task :messages:generateReleaseResources
> Task :plenty-apps:commons:writeReleaseAarMetadata
> Task :contacts:parseReleaseLocalResources
> Task :plenty-apps:commons:extractDeepLinksRelease
> Task :plenty-apps:commons:mapReleaseSourceSetPaths

> Task :plenty-apps:commons:processReleaseManifest
/home/runner/work/plenty-talk/plenty-talk/plenty-apps/commons/src/main/AndroidManifest.xml:55:5-57:31 Warning:
	uses-permission#android.permission.USE_BIOMETRIC was tagged at AndroidManifest.xml:55 to remove other declarations but no other declaration present
/home/runner/work/plenty-talk/plenty-talk/plenty-apps/commons/src/main/AndroidManifest.xml:59:5-61:31 Warning:
	uses-permission#${applicationId}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION was tagged at AndroidManifest.xml:59 to remove other declarations but no other declaration present
/home/runner/work/plenty-talk/plenty-talk/plenty-apps/commons/src/main/AndroidManifest.xml:64:5-66:31 Warning:
	uses-permission#com.samsung.android.providers.context.permission.WRITE_USE_APP_FEATURE_SURVEY was tagged at AndroidManifest.xml:64 to remove other declarations but no other declaration present
/home/runner/work/plenty-talk/plenty-talk/plenty-apps/commons/src/main/AndroidManifest.xml:93:9-96:57 Warning:
	activity#com.journeyapps.barcodescanner.CaptureActivity@android:screenOrientation was tagged at AndroidManifest.xml:93 to replace other declarations but no other declaration present

> Task :plenty-apps:commons:generateReleaseAssets UP-TO-DATE
> Task :messages:packageReleaseResources
> Task :messages:generateReleaseBuildConfig
> Task :messages:processReleaseNavigationResources
> Task :plenty-apps:commons:parseReleaseLocalResources
> Task :plenty-apps:commons:mergeReleaseAssets
> Task :messages:javaPreCompileRelease
> Task :messages:parseReleaseLocalResources
> Task :plenty-apps:commons:compileReleaseLibraryResources
> Task :app:dataBindingMergeDependencyArtifactsFossTalkRelease
> Task :app:extractFossTalkReleaseSupportedLocales
> Task :app:mapFossTalkReleaseSourceSetPaths
> Task :app:checkFossTalkReleaseDuplicateClasses
> Task :contacts:extractReleaseSupportedLocales
> Task :messages:extractReleaseSupportedLocales
> Task :app:generateFossTalkReleaseResources
> Task :app:generateFossTalkReleaseLocaleConfig
> Task :app:generateFossTalkReleaseBuildConfig
> Task :plenty-apps:commons:dataBindingGenBaseClassesRelease
> Task :plenty-apps:commons:generateReleaseRFile
> Task :contacts:dataBindingGenBaseClassesRelease
> Task :messages:dataBindingGenBaseClassesRelease
> Task :contacts:generateReleaseRFile
> Task :app:mergeFossTalkReleaseResources
> Task :app:packageFossTalkReleaseResources
> Task :app:dataBindingGenBaseClassesFossTalkRelease
> Task :messages:generateReleaseRFile
> Task :app:processFossTalkReleaseNavigationResources
> Task :app:javaPreCompileFossTalkRelease
> Task :contacts:prepareReleaseArtProfile
> Task :messages:prepareReleaseArtProfile
> Task :app:parseFossTalkReleaseLocalResources
> Task :app:mergeFossTalkReleaseArtProfile
> Task :contacts:writeReleaseAarMetadata
> Task :messages:writeReleaseAarMetadata
> Task :app:compileFossTalkReleaseNavigationResources
> Task :app:createFossTalkReleaseCompatibleScreenManifests
> Task :app:checkFossTalkReleaseAarMetadata
> Task :app:extractDeepLinksFossTalkRelease
> Task :contacts:extractDeepLinksRelease
> Task :app:generateFossTalkReleaseRFile
> Task :messages:extractDeepLinksRelease
> Task :contacts:mapReleaseSourceSetPaths

> Task :contacts:processReleaseManifest
/home/runner/work/plenty-talk/plenty-talk/contacts/src/main/AndroidManifest.xml:18:5-20:31 Warning:
	uses-permission#android.permission.USE_FINGERPRINT was tagged at AndroidManifest.xml:18 to remove other declarations but no other declaration present

> Task :messages:processReleaseManifest
/home/runner/work/plenty-talk/plenty-talk/messages/src/main/AndroidManifest.xml:21:5-23:31 Warning:
	uses-permission#android.permission.USE_BIOMETRIC was tagged at AndroidManifest.xml:21 to remove other declarations but no other declaration present

> Task :messages:mapReleaseSourceSetPaths
> Task :contacts:compileReleaseLibraryResources

> Task :app:processFossTalkReleaseMainManifest
/home/runner/work/plenty-talk/plenty-talk/app/src/main/AndroidManifest.xml Warning:
	uses-permission#com.samsung.android.providers.context.permission.WRITE_USE_APP_FEATURE_SURVEY was tagged at AndroidManifest.xml:0 to remove other declarations but no other declaration present

> Task :app:processFossTalkReleaseManifest
> Task :app:extractProguardFiles
> Task :app:mergeFossTalkReleaseStartupProfile
> Task :app:generateFossTalkReleaseAssets UP-TO-DATE
> Task :contacts:generateReleaseAssets UP-TO-DATE
> Task :contacts:mergeReleaseAssets
> Task :messages:generateReleaseAssets UP-TO-DATE
> Task :messages:mergeReleaseAssets
> Task :messages:compileReleaseLibraryResources
> Task :app:mergeFossTalkReleaseAssets
> Task :app:processFossTalkReleaseManifestForPackage
> Task :app:compressFossTalkReleaseAssets
> Task :app:extractFossTalkReleaseVersionControlInfo
> Task :app:writeFossTalkReleaseAppMetadata
> Task :app:writeFossTalkReleaseSigningConfigVersions
> Task :app:processFossTalkReleaseResources
> Task :plenty-apps:commons:kspReleaseKotlin
```
