#!/usr/bin/env python3
"""Brings a Fossify app (Messages or Contacts) into Plenty Talk as an Android library module.

    python3 tools/import_module.py <path to Fossify app checkout> <module name> <resource prefix>

What it does, so it can be run again on a newer Fossify version:
  - copies app/ to <module>/, folding the foss build's resources into main (no build variants in a library)
  - writes a library build.gradle.kts
  - strips the manifest down to what a library may declare: no launcher icons (activity-alias), no
    launcher entry, no <application> attributes (Plenty Talk's own manifest sets those)
  - renames resources whose names clash with Plenty Talk's (Fossify Phone's) or the other module's,
    prefixing them and fixing every reference: R.type.name, @type/name, ViewBinding classes
  - keeps launcher icons and app names, which Plenty Talk's own resources override
"""
import os
import re
import shutil
import sys

src, module, prefix = sys.argv[1], sys.argv[2], sys.argv[3]
root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
dst = os.path.join(root, module)
pkg_dir = {'messages': 'org/fossify/messages', 'contacts': 'org/fossify/contacts'}[module]

# ---------------------------------------------------------------- copy
if os.path.exists(dst):
    shutil.rmtree(dst)
shutil.copytree(os.path.join(src, 'app'), dst, ignore=shutil.ignore_patterns('gplay', 'build', 'lint-baseline.xml'))
foss = os.path.join(dst, 'src', 'foss')
if os.path.exists(foss):
    shutil.copytree(os.path.join(foss, 'res'), os.path.join(dst, 'src', 'main', 'res'), dirs_exist_ok=True)
    shutil.rmtree(foss)
# the library build file lives in tools/ (Fossify's is an app build file)
shutil.copy(os.path.join(root, 'tools', f'{module}.build.gradle.kts'), os.path.join(dst, 'build.gradle.kts'))
res = os.path.join(dst, 'src', 'main', 'res')
# English only (Plenty decision): drop translations
for d in os.listdir(res):
    p = os.path.join(res, d)
    if d.startswith('values-') and os.path.isdir(p) and os.listdir(p) == ['strings.xml']:
        shutil.rmtree(p)
    elif d.startswith('values-') and os.path.exists(os.path.join(p, 'strings.xml')) and not d.startswith(('values-night', 'values-v', 'values-sw', 'values-land')):
        os.remove(os.path.join(p, 'strings.xml'))
        if not os.listdir(p):
            os.rmdir(p)

# Launcher icons and app names stay in the module: Plenty Talk's own resources of the same names win when
# the app is built, so Messages' and Contacts' screens show Plenty Talk's name and icons.

def all_files(exts):
    for base, _, files in os.walk(dst):
        for f in files:
            if f.endswith(exts):
                yield os.path.join(base, f)

def edit(path, fn):
    s = open(path, encoding='utf8').read()
    t = fn(s)
    if t != s:
        open(path, 'w', encoding='utf8').write(t)

# ---------------------------------------------------------------- renames
camel = lambda n: ''.join(x.capitalize() for x in n.split('_'))
FILE_TYPES = {'layout', 'menu', 'drawable', 'xml'}
CLASHES = {
    'messages': {
        'layout': ['activity_main', 'activity_settings'],
        'string': ['faq_1_text', 'faq_1_title', 'faq_2_text', 'faq_2_title', 'faq_3_text', 'faq_3_title', 'faq_4_text', 'faq_4_title', 'package_name'],
    },
    'contacts': {
        'layout': ['activity_main', 'activity_settings', 'dialog_change_sorting', 'dialog_filter_contact_sources', 'dialog_manage_visible_tabs',
                   'dialog_select_contact', 'fragment_contacts', 'fragment_favorites', 'item_filter_contact_source', 'dialog_add_favorites',
                   'fragment_letters_layout'],
        'menu': ['menu'],
        'drawable': ['ripple_selector_background_circle', 'selector_clickable_circle'],
        'xml': ['searchable'],
        'dimen': ['dialpad_button_size'],
        'integer': ['default_font_size', 'default_sorting'],
        'style': ['roundedImageView'],
        'string': ['faq_1_text', 'faq_1_title', 'faq_2_text', 'faq_2_title', 'faq_3_text', 'faq_3_title', 'dialpad', 'package_name'],
    },
}[module]

# only rename what actually exists here
def exists(t, n):
    if t in FILE_TYPES:
        return any(os.path.exists(os.path.join(res, d, f'{n}.xml')) or os.path.exists(os.path.join(res, d, f'{n}.png')) for d in os.listdir(res) if d.split('-')[0] == t)
    pat = re.compile(rf'<[a-z-]+\s+name="{re.escape(n)}"')
    return any(pat.search(open(os.path.join(res, d, f), encoding='utf8').read()) for d in os.listdir(res) if d.startswith('values') for f in os.listdir(os.path.join(res, d)))

renames = [(t, n, f'{prefix}_{n}' if t != 'style' else f'{camel(prefix)}{n[0].upper()}{n[1:]}') for t, ns in CLASHES.items() for n in ns if exists(t, n)]

for t, old, new in renames:
    if t in FILE_TYPES:
        for d in os.listdir(res):
            if d.split('-')[0] == t:
                for ext in ('.xml', '.png', '.webp'):
                    p = os.path.join(res, d, old + ext)
                    if os.path.exists(p):
                        os.rename(p, os.path.join(res, d, new + ext))
    else:
        for d in os.listdir(res):
            if d.startswith('values'):
                for f in os.listdir(os.path.join(res, d)):
                    edit(os.path.join(res, d, f), lambda s: re.sub(rf'(<[a-z-]+\s+name="){re.escape(old)}"', rf'\g<1>{new}"', s))
    rt = 'style' if t == 'style' else t
    for p in all_files(('.kt', '.java')):
        def fix(s, t=t, old=old, new=new):
            s = re.sub(rf'\bR\.{rt}\.{re.escape(old)}\b', f'R.{rt}.{new}', s)
            if t == 'layout':
                s = re.sub(rf'\b{camel(old)}Binding\b', f'{camel(new)}Binding', s)
            return s
        edit(p, fix)
    for p in all_files(('.xml',)):
        def fixx(s, t=t, old=old, new=new):
            s = re.sub(rf'@{rt}/{re.escape(old)}\b', f'@{rt}/{new}', s)
            if t == 'style':
                s = re.sub(rf'parent="{re.escape(old)}"', f'parent="{new}"', s)
            return s
        edit(p, fixx)

for d in ('debug',):
    p = os.path.join(dst, 'src', d)
    if os.path.exists(p):
        shutil.rmtree(p)
pp = os.path.join(res, 'xml', 'provider_paths.xml')
if os.path.exists(pp):
    os.remove(pp)

# Kotlin 2.4: a binding include is a binding, not a View
cs = os.path.join(dst, 'src', 'main', 'kotlin', 'org', 'fossify', 'contacts', 'dialogs', 'ChangeSortingDialog.kt')
if os.path.exists(cs):
    edit(cs, lambda s: s.replace('divider.beGoneIf(', 'divider.root.beGoneIf('))

# screens that go back to the module's own main screen go to Plenty Talk's instead
for p in all_files(('.kt',)):
    if os.path.basename(p) not in ('MainActivity.kt', 'SplashActivity.kt'):
        edit(p, lambda s: s.replace('Intent(this, MainActivity::class.java)', 'Intent().setClassName(this, "org.fossify.phone.activities.MainActivity")'))

# a library's BuildConfig has no app ID or version: ask the running app instead
for p in all_files(('.kt',)):
    edit(p, lambda s: s.replace('BuildConfig.APPLICATION_ID', 'packageName')
         .replace('BuildConfig.VERSION_NAME', '(packageManager.getPackageInfo(packageName, 0).versionName ?: "")')
         .replace('BuildConfig.VERSION_CODE', 'androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(packageManager.getPackageInfo(packageName, 0)).toInt()'))

# Inside Plenty Talk every screen is a Phone, Messages and Contacts screen at once (each app's dialogs
# expect its own kind of screen): Phone's SimpleActivity builds on Messages', which builds on Contacts'.
simple = os.path.join(dst, 'src', 'main', 'kotlin', 'org', 'fossify', 'messages', 'activities', 'SimpleActivity.kt')
if os.path.exists(simple):
    edit(simple, lambda s: s.replace('open class SimpleActivity : BaseSimpleActivity()', 'open class SimpleActivity : org.fossify.contacts.activities.SimpleActivity()'))

# Plenty Talk's own application class builds on Messages' (contacts watcher, scheduled messages)
app_kt = os.path.join(dst, 'src', 'main', 'kotlin', 'org', 'fossify', 'messages', 'App.kt')
if os.path.exists(app_kt):
    edit(app_kt, lambda s: s.replace('\nclass App : FossifyApp()', '\nopen class App : FossifyApp()'))

# ---------------------------------------------------------------- manifest
man = os.path.join(dst, 'src', 'main', 'AndroidManifest.xml')
def fix_manifest(s):
    s = re.sub(r'\s*<activity-alias.*?</activity-alias>', '', s, flags=re.S)
    s = re.sub(r'<application\b[^>]*>', '<application>', s, flags=re.S)
    s = re.sub(r'\s*<category android:name="android.intent.category.LAUNCHER"\s*/>', '', s)
    s = re.sub(r'\s+package="[^"]+"', '', s)
    # shared screens from Plenty Apps (About, Customise, Blocked numbers...) are declared once, by Plenty Talk
    s = re.sub(r'\s*<activity\s+android:name="org\.fossify\.commons\.[^"]+"[^>]*?(/>|>.*?</activity>)', '', s, flags=re.S)
    # going "up" from a Messages or Contacts screen lands on Plenty Talk's main screen
    s = s.replace('android:parentActivityName=".activities.MainActivity"', 'android:parentActivityName="org.fossify.phone.activities.MainActivity"')
    # the phone's "app settings" shortcut opens Plenty Talk's settings, not the module's old screen
    s = re.sub(r'\s*<intent-filter>\s*<action android:name="android.intent.action.APPLICATION_PREFERENCES" />\s*<category android:name="android.intent.category.DEFAULT" />\s*</intent-filter>', '', s)
    # one FileProvider for the whole app, declared by Plenty Talk (paths merged in app/src/main/res/xml/provider_paths.xml)
    s = re.sub(r'\s*<provider\s+android:name="androidx.core.content.FileProvider".*?</provider>', '', s, flags=re.S)
    # private contacts: per-app authority so Plenty Talk and Plenty Contacts can both be installed
    s = s.replace('android:authorities="org.fossify.commons.contactsprovider"', 'android:authorities="${applicationId}.contactsprovider"')
    return s
edit(man, fix_manifest)
for d in os.listdir(os.path.join(dst, 'src')):
    m = os.path.join(dst, 'src', d, 'AndroidManifest.xml')
    if d != 'main' and os.path.exists(m):
        edit(m, fix_manifest)

# ---------------------------------------------------------------- Plenty's additions
# New files for this module (Plenty Talk's tab views and wording) live in overlays/<module>/ so they
# survive re-importing a newer Fossify version.
overlay = os.path.join(root, 'overlays', module)
if os.path.exists(overlay):
    shutil.copytree(overlay, dst, dirs_exist_ok=True)

print(f'{module}: renamed {len(renames)} resources:', ', '.join(f'{t}/{o}' for t, o, _ in renames))
