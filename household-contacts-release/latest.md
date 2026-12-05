# household-contacts-release: cancelled

- commit: 12d980123ad25312166800e78152ae42249c7f9e
- ref: main
- run: https://github.com/plentysoftware/plenty-talk/actions/runs/47551409997
- time: 2026-12-05T18:04:48Z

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
> Task :app:preFossContactsReleaseBuild UP-TO-DATE
> Task :plenty-apps:commons:preReleaseBuild UP-TO-DATE
> Task :plenty-apps:commons:mergeReleaseJniLibFolders
> Task :app:mergeFossContactsReleaseJniLibFolders
> Task :contacts:preBuild UP-TO-DATE
> Task :contacts:preReleaseBuild UP-TO-DATE
> Task :plenty-apps:commons:mergeReleaseNativeLibs NO-SOURCE
> Task :contacts:mergeReleaseJniLibFolders
> Task :contacts:mergeReleaseNativeLibs NO-SOURCE
> Task :plenty-apps:commons:copyReleaseJniLibsProjectOnly
> Task :contacts:copyReleaseJniLibsProjectOnly
> Task :contacts:dataBindingMergeDependencyArtifactsRelease
> Task :plenty-apps:commons:dataBindingMergeDependencyArtifactsRelease
> Task :contacts:generateReleaseResources
> Task :plenty-apps:commons:generateReleaseResources
> Task :contacts:packageReleaseResources
> Task :contacts:generateReleaseBuildConfig
> Task :contacts:processReleaseNavigationResources
> Task :contacts:javaPreCompileRelease
> Task :contacts:parseReleaseLocalResources
> Task :app:checkFossContactsReleaseDuplicateClasses
> Task :app:dataBindingMergeDependencyArtifactsFossContactsRelease
> Task :app:extractFossContactsReleaseSupportedLocales
> Task :app:mapFossContactsReleaseSourceSetPaths
> Task :contacts:extractReleaseSupportedLocales
> Task :app:generateFossContactsReleaseResources
> Task :app:generateFossContactsReleaseBuildConfig
> Task :app:javaPreCompileFossContactsRelease
> Task :contacts:prepareReleaseArtProfile
> Task :contacts:writeReleaseAarMetadata
> Task :app:createFossContactsReleaseCompatibleScreenManifests
> Task :app:extractDeepLinksFossContactsRelease
> Task :plenty-apps:commons:packageReleaseResources
> Task :contacts:extractDeepLinksRelease
> Task :plenty-apps:commons:processReleaseNavigationResources
> Task :contacts:mapReleaseSourceSetPaths
> Task :plenty-apps:commons:extractReleaseSupportedLocales
> Task :plenty-apps:commons:prepareReleaseArtProfile
> Task :plenty-apps:commons:javaPreCompileRelease
> Task :plenty-apps:commons:writeReleaseAarMetadata
> Task :plenty-apps:commons:extractDeepLinksRelease
> Task :app:extractProguardFiles
> Task :plenty-apps:commons:mapReleaseSourceSetPaths

> Task :contacts:processReleaseManifest
/home/runner/work/plenty-talk/plenty-talk/contacts/src/main/AndroidManifest.xml:18:5-20:31 Warning:
	uses-permission#android.permission.USE_FINGERPRINT was tagged at AndroidManifest.xml:18 to remove other declarations but no other declaration present

> Task :plenty-apps:commons:generateReleaseAssets UP-TO-DATE

> Task :plenty-apps:commons:processReleaseManifest
/home/runner/work/plenty-talk/plenty-talk/plenty-apps/commons/src/main/AndroidManifest.xml:55:5-57:31 Warning:
	uses-permission#android.permission.USE_BIOMETRIC was tagged at AndroidManifest.xml:55 to remove other declarations but no other declaration present
/home/runner/work/plenty-talk/plenty-talk/plenty-apps/commons/src/main/AndroidManifest.xml:59:5-61:31 Warning:
	uses-permission#${applicationId}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION was tagged at AndroidManifest.xml:59 to remove other declarations but no other declaration present
/home/runner/work/plenty-talk/plenty-talk/plenty-apps/commons/src/main/AndroidManifest.xml:64:5-66:31 Warning:
	uses-permission#com.samsung.android.providers.context.permission.WRITE_USE_APP_FEATURE_SURVEY was tagged at AndroidManifest.xml:64 to remove other declarations but no other declaration present
/home/runner/work/plenty-talk/plenty-talk/plenty-apps/commons/src/main/AndroidManifest.xml:93:9-96:57 Warning:
	activity#com.journeyapps.barcodescanner.CaptureActivity@android:screenOrientation was tagged at AndroidManifest.xml:93 to replace other declarations but no other declaration present

> Task :app:mergeFossContactsReleaseStartupProfile
> Task :app:generateFossContactsReleaseAssets UP-TO-DATE
> Task :contacts:generateReleaseAssets UP-TO-DATE
> Task :plenty-apps:commons:mergeReleaseAssets
> Task :contacts:mergeReleaseAssets
> Task :contacts:compileReleaseLibraryResources
> Task :plenty-apps:commons:parseReleaseLocalResources
> Task :app:mergeFossContactsReleaseNativeLibs
> Task :app:generateFossContactsReleaseLocaleConfig
> Task :app:processFossContactsReleaseNavigationResources
> Task :plenty-apps:commons:compileReleaseLibraryResources

> Task :app:stripFossContactsReleaseDebugSymbols
Unable to strip the following libraries, packaging them as they are: libandroidx.graphics.path.so. Run with --info option to learn more.

> Task :plenty-apps:commons:dataBindingGenBaseClassesRelease
> Task :plenty-apps:commons:generateReleaseRFile
> Task :app:extractFossContactsReleaseNativeSymbolTables
> Task :contacts:dataBindingGenBaseClassesRelease
> Task :app:mergeFossContactsReleaseNativeDebugMetadata NO-SOURCE
> Task :app:mergeFossContactsReleaseResources
> Task :app:dataBindingGenBaseClassesFossContactsRelease
> Task :contacts:generateReleaseRFile
> Task :app:packageFossContactsReleaseResources
> Task :app:parseFossContactsReleaseLocalResources
> Task :app:mergeFossContactsReleaseArtProfile
> Task :app:compileFossContactsReleaseNavigationResources
> Task :app:checkFossContactsReleaseAarMetadata
> Task :app:generateFossContactsReleaseRFile

> Task :app:processFossContactsReleaseMainManifest
/home/runner/work/plenty-talk/plenty-talk/app/src/contacts/AndroidManifest.xml Warning:
	uses-permission#com.samsung.android.providers.context.permission.WRITE_USE_APP_FEATURE_SURVEY was tagged at AndroidManifest.xml:0 to remove other declarations but no other declaration present

> Task :app:processFossContactsReleaseManifest
> Task :app:mergeFossContactsReleaseAssets
> Task :app:compressFossContactsReleaseAssets
> Task :app:extractFossContactsReleaseVersionControlInfo
> Task :app:writeFossContactsReleaseAppMetadata
> Task :app:processFossContactsReleaseManifestForPackage
> Task :app:writeFossContactsReleaseSigningConfigVersions
> Task :app:processFossContactsReleaseResources
> Task :plenty-apps:commons:kspReleaseKotlin
```
