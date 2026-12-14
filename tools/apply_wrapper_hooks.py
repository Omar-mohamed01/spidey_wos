#!/usr/bin/env python3
"""Stage MGS:TS Android Wrapper files and apply resilient hooks into dolphin-src."""

import re
import shutil
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DOLPHIN = ROOT / "dolphin-src"
ANDROID_MAIN = DOLPHIN / "Source/Android/app/src/main"


def stage_wrapper_files() -> None:
    wrapper_java = ROOT / "wrapper/android/java"
    if wrapper_java.exists():
        shutil.copytree(wrapper_java, ANDROID_MAIN / "java", dirs_exist_ok=True)

    wrapper_res = ROOT / "wrapper/android/res"
    if wrapper_res.exists():
        shutil.copytree(wrapper_res, ANDROID_MAIN / "res", dirs_exist_ok=True)

    wrapper_jni = ROOT / "wrapper/android/jni"
    if wrapper_jni.exists():
        shutil.copytree(wrapper_jni, DOLPHIN / "Source/Android/jni", dirs_exist_ok=True)

    riiv_dest = ANDROID_MAIN / "assets/Wrapper/Riivolution"
    riiv_dest.mkdir(parents=True, exist_ok=True)
    xml_src = ROOT / "localization/ggse01/GGSE_AR.xml"
    if xml_src.exists():
        shutil.copy2(xml_src, riiv_dest / "GGSE_AR.xml")
    ar_dir = ROOT / "localization/ggse01/GGSE_AR"
    if ar_dir.exists():
        shutil.copytree(ar_dir, riiv_dest / "GGSE_AR", dirs_exist_ok=True)


def generate_launch_helper() -> None:
    emu_kt = next(ANDROID_MAIN.rglob("EmulationActivity.kt"))
    src = emu_kt.read_text(encoding="utf-8")
    pkg_match = re.search(r"^package\s+([\w.]+)", src, re.M)
    emu_pkg = pkg_match.group(1) if pkg_match else "org.dolphinemu.dolphinemu.activities"

    helper = ANDROID_MAIN / "java/org/dolphinemu/dolphinemu/wrapper/WrapperLaunchHelper.kt"
    launches = re.findall(r"fun\s+launch\s*\(([^)]*)\)", src, re.S)
    params = next((p for p in launches if "Array<String>" in p), launches[0] if launches else "")
    path_arg = "arrayOf(discPath)" if "Array<String>" in params else "discPath"
    if "riivolution" in params.lower() or "Boolean" in params:
        call = f"EmulationActivity.launch(activity, {path_arg}, false)"
    else:
        call = f"EmulationActivity.launch(activity, {path_arg})"

    helper.write_text(
        f"""package org.dolphinemu.dolphinemu.wrapper

import androidx.fragment.app.FragmentActivity
import {emu_pkg}.EmulationActivity

object WrapperLaunchHelper {{
    fun launchGame(activity: FragmentActivity, discPath: String) {{
        {call}
    }}
}}
""",
        encoding="utf-8",
    )
    print(f"Generated WrapperLaunchHelper using {emu_pkg}.EmulationActivity -> {call}")


def generate_gpu_driver_helper() -> None:
    helper = ANDROID_MAIN / "java/org/dolphinemu/dolphinemu/wrapper/WrapperGpuDriverHelper.kt"
    settings_kt = next(ANDROID_MAIN.rglob("SettingsActivity.kt"), None)
    menutag_kt = next(ANDROID_MAIN.rglob("MenuTag.kt"), None)
    body = 'activity.startActivity(Intent(activity, MainActivity::class.java))'
    imports = [
        "import android.content.Intent",
        "import androidx.fragment.app.FragmentActivity",
        "import org.dolphinemu.dolphinemu.ui.main.MainActivity",
    ]
    if settings_kt and menutag_kt:
        s_src = settings_kt.read_text(encoding="utf-8")
        m_src = menutag_kt.read_text(encoding="utf-8")
        s_pkg = re.search(r"^package\s+([\w.]+)", s_src, re.M).group(1)
        m_pkg = re.search(r"^package\s+([\w.]+)", m_src, re.M).group(1)
        tag = "GPU_DRIVERS" if "GPU_DRIVERS" in m_src else ("GRAPHICS" if "GRAPHICS" in m_src else None)
        if tag and "fun launch(" in s_src:
            imports = [
                "import androidx.fragment.app.FragmentActivity",
                f"import {s_pkg}.SettingsActivity",
                f"import {m_pkg}.MenuTag",
            ]
            body = f"SettingsActivity.launch(activity, MenuTag.{tag})"

    helper.write_text(
        "package org.dolphinemu.dolphinemu.wrapper\n\n"
        + "\n".join(imports)
        + f"""

object WrapperGpuDriverHelper {{
    fun openGpuDriverSettings(activity: FragmentActivity) {{
        {body}
    }}
}}
""",
        encoding="utf-8",
    )
    print(f"Generated WrapperGpuDriverHelper -> {body}")


def patch_emulation_hud_toggle() -> None:
    emu_kt = next(ANDROID_MAIN.rglob("EmulationActivity.kt"), None)
    if not emu_kt:
        print("EmulationActivity.kt not found; skipping HUD toggle hook.")
        return

    src = emu_kt.read_text(encoding="utf-8")
    if "menu_wrapper_hud_mode" in src:
        print("EmulationActivity.kt already contains menu_wrapper_hud_mode.")
        return

    for menu_name in ("menu_overlay_controls_wii.xml", "menu_overlay_controls_gc.xml"):
        menu_xml = next((ANDROID_MAIN / "res").rglob(menu_name), None)
        if menu_xml and menu_xml.exists():
            m_src = menu_xml.read_text(encoding="utf-8")
            if "menu_wrapper_hud_mode" not in m_src and "</menu>" in m_src:
                item_xml = (
                    '    <item\n'
                    '        android:id="@+id/menu_wrapper_hud_mode"\n'
                    '        android:title="HUD Mode: Dynamic" />\n'
                    '    <item\n'
                    '        android:id="@+id/menu_wrapper_dump_ram"\n'
                    '        android:title="Dump RAM (MEM1)" />\n'
                )
                m_src = m_src.replace("</menu>", item_xml + "</menu>", 1)
                menu_xml.write_text(m_src, encoding="utf-8")
                print(f"Injected HUD + Dump RAM items into {menu_xml.name}")

    if "import org.dolphinemu.dolphinemu.wrapper.WrapperHudHelper" not in src:
        src = re.sub(
            r"(^package\s+[\w.]+\s*\n)",
            r"\1\nimport org.dolphinemu.dolphinemu.wrapper.WrapperHudHelper\n",
            src,
            count=1,
            flags=re.M,
        )

    anchor = "popup.setOnMenuItemClickListener { item: MenuItem -> onOptionsItemSelected(item) }"
    if anchor in src:
        sync_code = (
            "menu.findItem(R.id.menu_wrapper_hud_mode)?.title = WrapperHudHelper.getMenuTitle(this)\n        "
        )
        src = src.replace(anchor, sync_code + anchor, 1)

    opt_match = re.search(r"(override\s+fun\s+onOptionsItemSelected\s*\(\s*item\s*:\s*MenuItem\s*\)\s*:\s*Boolean\s*\{)", src)
    if opt_match:
        pos = opt_match.end()
        handler = (
            "\n        when (item.itemId) {\n"
            "            R.id.menu_wrapper_hud_mode -> {\n"
            "                WrapperHudHelper.toggleHudMode(this)\n"
            "                item.title = WrapperHudHelper.getMenuTitle(this)\n"
            "                return true\n"
            "            }\n"
            "            R.id.menu_wrapper_dump_ram -> {\n"
            "                WrapperHudHelper.dumpRamSnapshot(this)\n"
            "                return true\n"
            "            }\n"
            "        }\n"
        )
        src = src[:pos] + handler + src[pos:]
        emu_kt.write_text(src, encoding="utf-8")
        print("Patched EmulationActivity.kt onOptionsItemSelected with HUD toggle + Dump RAM.")


def patch_native_memory_reader() -> None:
    native_kt = next(ANDROID_MAIN.rglob("NativeLibrary.kt"), None)
    main_cpp = DOLPHIN / "Source/Android/jni/MainAndroid.cpp"
    memmap_h = DOLPHIN / "Source/Core/Core/HW/Memmap.h"

    if native_kt and native_kt.exists():
        n_src = native_kt.read_text(encoding="utf-8")
        if "readGameMemoryU8" not in n_src:
            idx = n_src.rfind("}")
            if idx != -1:
                decls = (
                    "\n    @JvmStatic\n"
                    "    external fun readGameMemoryU8(address: Int): Int\n\n"
                    "    @JvmStatic\n"
                    "    external fun readGameMemoryU16(address: Int): Int\n\n"
                    "    @JvmStatic\n"
                    "    external fun readGameMemoryU32(address: Int): Int\n\n"
                    "    @JvmStatic\n"
                    "    external fun dumpGameMemory(outputPath: String): Boolean\n"
                )
                n_src = n_src[:idx] + decls + n_src[idx:]
                native_kt.write_text(n_src, encoding="utf-8")
                print("Patched NativeLibrary.kt with readGameMemoryU8/U16/U32 + dumpGameMemory.")

        if "applyXdeltaPatch" not in n_src:
            idx = n_src.rfind("}")
            if idx != -1:
                patch_decls = (
                    "\n    @JvmStatic\n"
                    "    external fun convertRvzToIso(srcPath: String, outPath: String): Boolean\n\n"
                    "    @JvmStatic\n"
                    "    external fun applyXdeltaPatch(srcIsoPath: String, patchPath: String, outIsoPath: String): Boolean\n\n"
                    "    @JvmStatic\n"
                    "    external fun cancelDiscPatch()\n\n"
                    "    @JvmStatic\n"
                    "    external fun getDiscPatchProgress(): Int\n\n"
                    "    @JvmStatic\n"
                    "    external fun getDiscPatchError(): String\n"
                )
                n_src = n_src[:idx] + patch_decls + n_src[idx:]
                native_kt.write_text(n_src, encoding="utf-8")
                print("Patched NativeLibrary.kt with xdelta + RVZ converter JNI methods.")

    if main_cpp.exists():
        c_src = main_cpp.read_text(encoding="utf-8")
        if "NativeLibrary_readGameMemoryU8" not in c_src:
            if '#include "Core/HW/Memmap.h"' not in c_src:
                c_src = c_src.replace(
                    '#include "Core/System.h"',
                    '#include "Core/HW/Memmap.h"\n#include "Core/System.h"',
                    1,
                )

            use_guard = False
            if memmap_h.exists():
                mh_src = memmap_h.read_text(encoding="utf-8")
                use_guard = bool(re.search(r"Read_U8\s*\(\s*const\s+Core::CPUThreadGuard", mh_src))

            if use_guard:
                read_u8 = "const Core::CPUThreadGuard guard(system);\n  return static_cast<jint>(system.GetMemory().Read_U8(guard, static_cast<u32>(address)));"
                read_u16 = "const Core::CPUThreadGuard guard(system);\n  return static_cast<jint>(system.GetMemory().Read_U16(guard, static_cast<u32>(address)));"
                read_u32 = "const Core::CPUThreadGuard guard(system);\n  return static_cast<jint>(system.GetMemory().Read_U32(guard, static_cast<u32>(address)));"
                dump_loop = (
                    "const Core::CPUThreadGuard guard(system);\n"
                    "  auto& mem = system.GetMemory();\n"
                    "  std::vector<u8> buf(0x1800000);\n"
                    "  for (u32 off = 0; off < 0x1800000; off += 4)\n"
                    "  {\n"
                    "    const u32 val = mem.Read_U32(guard, 0x80000000u + off);\n"
                    "    buf[off + 0] = static_cast<u8>((val >> 24) & 0xFF);\n"
                    "    buf[off + 1] = static_cast<u8>((val >> 16) & 0xFF);\n"
                    "    buf[off + 2] = static_cast<u8>((val >> 8) & 0xFF);\n"
                    "    buf[off + 3] = static_cast<u8>(val & 0xFF);\n"
                    "  }"
                )
            else:
                read_u8 = "return static_cast<jint>(system.GetMemory().Read_U8(static_cast<u32>(address)));"
                read_u16 = "return static_cast<jint>(system.GetMemory().Read_U16(static_cast<u32>(address)));"
                read_u32 = "return static_cast<jint>(system.GetMemory().Read_U32(static_cast<u32>(address)));"
                dump_loop = (
                    "auto& mem = system.GetMemory();\n"
                    "  std::vector<u8> buf(0x1800000);\n"
                    "  for (u32 off = 0; off < 0x1800000; off += 4)\n"
                    "  {\n"
                    "    const u32 val = mem.Read_U32(0x80000000u + off);\n"
                    "    buf[off + 0] = static_cast<u8>((val >> 24) & 0xFF);\n"
                    "    buf[off + 1] = static_cast<u8>((val >> 16) & 0xFF);\n"
                    "    buf[off + 2] = static_cast<u8>((val >> 8) & 0xFF);\n"
                    "    buf[off + 3] = static_cast<u8>(val & 0xFF);\n"
                    "  }"
                )

            jni_funcs = f"""
JNIEXPORT jint JNICALL Java_org_dolphinemu_dolphinemu_NativeLibrary_readGameMemoryU8(
    JNIEnv*, jclass, jint address)
{{
  auto& system = Core::System::GetInstance();
  if (!Core::IsRunning(system))
    return 0;
  {read_u8}
}}

JNIEXPORT jint JNICALL Java_org_dolphinemu_dolphinemu_NativeLibrary_readGameMemoryU16(
    JNIEnv*, jclass, jint address)
{{
  auto& system = Core::System::GetInstance();
  if (!Core::IsRunning(system))
    return 0;
  {read_u16}
}}

JNIEXPORT jint JNICALL Java_org_dolphinemu_dolphinemu_NativeLibrary_readGameMemoryU32(
    JNIEnv*, jclass, jint address)
{{
  auto& system = Core::System::GetInstance();
  if (!Core::IsRunning(system))
    return 0;
  {read_u32}
}}

JNIEXPORT jboolean JNICALL Java_org_dolphinemu_dolphinemu_NativeLibrary_dumpGameMemory(
    JNIEnv* env, jclass, jstring jOutPath)
{{
  auto& system = Core::System::GetInstance();
  if (!Core::IsRunning(system))
    return JNI_FALSE;
  const std::string out_path = GetJString(env, jOutPath);
  FILE* fp = std::fopen(out_path.c_str(), "wb");
  if (!fp)
    return JNI_FALSE;
  {dump_loop}
  const size_t written = std::fwrite(buf.data(), 1, buf.size(), fp);
  std::fclose(fp);
  return written == buf.size() ? JNI_TRUE : JNI_FALSE;
}}
"""
            end_brace = c_src.rfind("}")
            if end_brace != -1:
                c_src = c_src[:end_brace] + jni_funcs + c_src[end_brace:]
                main_cpp.write_text(c_src, encoding="utf-8")
                print(f"Patched MainAndroid.cpp with JNI memory readers + dumpGameMemory (CPUThreadGuard={use_guard}).")


def patch_cmake_xdelta3() -> None:
    cmake_file = DOLPHIN / "Source/Android/jni/CMakeLists.txt"
    if not cmake_file.exists():
        print("Source/Android/jni/CMakeLists.txt not found; skipping xdelta3 CMake hook.")
        return

    src = cmake_file.read_text(encoding="utf-8")
    if "WrapperPatcher.cpp" in src:
        print("CMakeLists.txt already contains WrapperPatcher.cpp.")
        return

    lzma_h = next((DOLPHIN / "Externals").rglob("lzma.h"), None)
    lzma_inc = lzma_h.parent.as_posix() if lzma_h else ""
    lzma_target = None
    for cm in (DOLPHIN / "Externals").rglob("CMakeLists.txt"):
        cm_txt = cm.read_text(encoding="utf-8", errors="ignore")
        m = re.search(r"add_library\(\s*(lzma\w*|liblzma)\b", cm_txt)
        if m:
            lzma_target = m.group(1)
            break

    if "MainAndroid.cpp" in src:
        src = src.replace(
            "MainAndroid.cpp",
            "MainAndroid.cpp\n  WrapperPatcher.cpp\n  xdelta3/xdelta3.c",
            1,
        )
        defs = (
            "XD3_POSIX=1;XD3_USE_LARGEFILE64=1;EXTERNAL_COMPRESSION=0;"
            "SECONDARY_DJW=1;SECONDARY_FGK=1;XD3_MAIN=0;"
            "SIZEOF_SIZE_T=8;SIZEOF_UNSIGNED_INT=4;SIZEOF_UNSIGNED_LONG=8;SIZEOF_UNSIGNED_LONG_LONG=8"
        )
        if lzma_inc:
            defs += ";SECONDARY_LZMA=1"
            src += f'\ninclude_directories("{lzma_inc}")\n'
        src += (
            "\nset_source_files_properties(WrapperPatcher.cpp xdelta3/xdelta3.c PROPERTIES COMPILE_DEFINITIONS\n"
            f'  "{defs}"\n'
            ")\n"
        )
        if lzma_target and "target_link_libraries" in src:
            src = re.sub(
                r"(target_link_libraries\s*\(\s*main(?:\s+(?:PRIVATE|PUBLIC|INTERFACE))?\b)",
                rf"\1\n  {lzma_target}",
                src,
                count=1,
            )
        cmake_file.write_text(src, encoding="utf-8")
        print(f"Patched CMakeLists.txt with WrapperPatcher.cpp + xdelta3/xdelta3.c (lzma_inc={lzma_inc}, target={lzma_target}).")


def patch_input_overlay_dynamic_hud() -> None:
    overlay_kt = next(ANDROID_MAIN.rglob("InputOverlay.kt"), None)
    if not overlay_kt or not overlay_kt.exists():
        print("InputOverlay.kt not found; skipping Dynamic HUD overlay hook.")
        return

    src = overlay_kt.read_text(encoding="utf-8")
    if "WrapperMgsHudOverlay" in src:
        print("InputOverlay.kt already patched for WrapperMgsHudOverlay.")
        return

    src = re.sub(
        r"(^package\s+[\w.]+\s*\n)",
        r"\1\nimport org.dolphinemu.dolphinemu.wrapper.WrapperConfig\nimport org.dolphinemu.dolphinemu.wrapper.WrapperMgsHudOverlay\n",
        src,
        count=1,
        flags=re.M,
    )

    draw_target = "    override fun draw(canvas: Canvas) {\n        super.draw(canvas)"
    if draw_target in src:
        src = src.replace(
            draw_target,
            "    override fun draw(canvas: Canvas) {\n"
            "        super.draw(canvas)\n"
            "        if (!editMode && WrapperConfig(context).dynamicHudEnabled) {\n"
            "            WrapperMgsHudOverlay.onDraw(context, canvas, width, height)\n"
            "            postInvalidateDelayed(60)\n"
            "            return\n"
            "        }",
            1,
        )

    touch_target = "        if (editMode) {\n            return onTouchWhileEditing(event)\n        }"
    if touch_target in src:
        src = src.replace(
            touch_target,
            "        if (editMode) {\n"
            "            return onTouchWhileEditing(event)\n"
            "        }\n"
            "        if (WrapperConfig(context).dynamicHudEnabled) {\n"
            "            WrapperMgsHudOverlay.onTouch(context, event, controllerIndex, width, height)\n"
            "            invalidate()\n"
            "            return true\n"
            "        }",
            1,
        )

    overlay_kt.write_text(src, encoding="utf-8")
    print("Patched InputOverlay.kt with WrapperMgsHudOverlay.")


def patch_manifest() -> None:
    manifest = ANDROID_MAIN / "AndroidManifest.xml"
    src = manifest.read_text(encoding="utf-8")

    src = re.sub(r'android:label="[^"]*"', 'android:label="Spider-Man: Web of Shadows"', src, count=1)
    src = re.sub(r'android:icon="[^"]*"', 'android:icon="@drawable/ic_mgs_launcher"', src, count=1)
    if 'android:roundIcon="' in src:
        src = re.sub(r'android:roundIcon="[^"]*"', 'android:roundIcon="@drawable/ic_mgs_launcher"', src, count=1)

    if "WrapperLauncherActivity" not in src:
        launcher_filter = re.search(
            r'(<intent-filter>\s*<action android:name="android\.intent\.action\.MAIN"\s*/>\s*<category android:name="android\.intent\.category\.LAUNCHER"\s*/>\s*</intent-filter>)',
            src,
            re.S,
        )
        if launcher_filter:
            filter_xml = launcher_filter.group(1)
            src = src.replace(filter_xml, "", 1)
        else:
            filter_xml = (
                '<intent-filter>'
                '<action android:name="android.intent.action.MAIN" />'
                '<category android:name="android.intent.category.LAUNCHER" />'
                '</intent-filter>'
            )

        wrapper_activity = (
            '\n        <activity\n'
            '            android:name="org.dolphinemu.dolphinemu.wrapper.WrapperLauncherActivity"\n'
            '            android:label="Spider-Man: Web of Shadows"\n'
            '            android:exported="true"\n'
            '            android:theme="@style/Theme.AppCompat.NoActionBar">\n'
            f'            {filter_xml}\n'
            '        </activity>\n'
        )
        editor_activity = (
            '\n        <activity\n'
            '            android:name="org.dolphinemu.dolphinemu.wrapper.WrapperHudEditorActivity"\n'
            '            android:label="HUD Layout Editor"\n'
            '            android:exported="false"\n'
            '            android:screenOrientation="sensorLandscape"\n'
            '            android:theme="@style/Theme.AppCompat.NoActionBar" />\n'
        )
        src = src.replace("</application>", wrapper_activity + editor_activity + "    </application>", 1)

    manifest.write_text(src, encoding="utf-8")
    print("Patched AndroidManifest.xml: label=MGS, icon=@drawable/ic_mgs_launcher, Theme.AppCompat.NoActionBar.")


def patch_exi_ipl_log() -> None:
    ipl_cpp = DOLPHIN / "Source/Core/Core/HW/EXI/EXI_DeviceIPL.cpp"
    if not ipl_cpp.exists():
        return
    src = ipl_cpp.read_text(encoding="utf-8")
    if "MGS_TS_FONT_DIAG" in src:
        return
    if "#include <fstream>" not in src:
        src = "#include <fstream>\n" + src
    target = 'LoadFileToIPL(File::GetSysDirectory() + GC_SYS_DIR + DIR_SEP + "font_japanese.bin"'
    if target in src:
        idx = src.find(";", src.find(target)) + 1
        diag = """
  {
    const std::string mod_font = File::GetUserPath(D_RIIVOLUTION_IDX) + "GGSE_AR" + DIR_SEP + "font_japanese.bin";
    const bool mod_exists = File::Exists(mod_font);
    if (mod_exists)
      LoadFileToIPL(mod_font, 0x1aff00);
    std::ofstream diag_out(File::GetUserPath(D_LOGS_IDX) + "mgs_font_diag.txt", std::ios::trunc);
    if (diag_out)
    {
      diag_out << "sys=" << (File::GetSysDirectory() + GC_SYS_DIR + DIR_SEP + "font_japanese.bin") << "\\n"
               << "mod=" << mod_font << " exists=" << mod_exists << "\\n"
               << "first8=" << std::hex
               << static_cast<int>(m_ipl[0x1aff00]) << " " << static_cast<int>(m_ipl[0x1aff01]) << " "
               << static_cast<int>(m_ipl[0x1aff02]) << " " << static_cast<int>(m_ipl[0x1aff03]) << " "
               << static_cast<int>(m_ipl[0x1aff04]) << " " << static_cast<int>(m_ipl[0x1aff05]) << " "
               << static_cast<int>(m_ipl[0x1aff06]) << " " << static_cast<int>(m_ipl[0x1aff07]) << "\\n";
    }
  }
"""
        src = src[:idx] + diag + src[idx:]
        ipl_cpp.write_text(src, encoding="utf-8")
        print("Injected MGS_TS_FONT_DIAG + mod_font loader into EXI_DeviceIPL.cpp.")



def configure_side_by_side_package() -> None:
    new_app_id = "org.dolphinemu.spideywos"
    new_app_name = "Spider-Man: Web of Shadows"

    gradle_file = DOLPHIN / "Source/Android/app/build.gradle.kts"
    if gradle_file.exists():
        g_src = gradle_file.read_text(encoding="utf-8")
        g_src_new, count = re.subn(
            r'applicationId\s*=\s*"org\.dolphinemu\.dolphinemu"',
            f'applicationId = "{new_app_id}"',
            g_src,
        )
        if count > 0:
            gradle_file.write_text(g_src_new, encoding="utf-8")
            print(f"Updated applicationId to {new_app_id}")

    manifest = ANDROID_MAIN / "AndroidManifest.xml"
    if manifest.exists():
        m_src = manifest.read_text(encoding="utf-8")
        m_src_new = m_src.replace(
            'android:authorities="org.dolphinemu.dolphinemu.',
            'android:authorities="${applicationId}.',
        )
        if m_src_new != m_src:
            manifest.write_text(m_src_new, encoding="utf-8")
            print("Updated AndroidManifest.xml authorities to use ${applicationId}")

    strings_xml = ANDROID_MAIN / "res/values/strings.xml"
    if strings_xml.exists():
        s_src = strings_xml.read_text(encoding="utf-8")
        s_src_new = re.sub(
            r'(<string name="app_name[^"]*">)[^<]+(</string>)',
            rf"\g<1>{new_app_name}\g<2>",
            s_src,
        )
        if s_src_new != s_src:
            strings_xml.write_text(s_src_new, encoding="utf-8")
            print(f"Updated app_name to {new_app_name}")


def patch_wii_motion_overrider() -> None:
    io_h = DOLPHIN / "Source/Core/InputCommon/ControllerInterface/Touch/InputOverrider.h"
    io_cpp = DOLPHIN / "Source/Core/InputCommon/ControllerInterface/Touch/InputOverrider.cpp"
    io_kt = next(ANDROID_MAIN.rglob("InputOverrider.kt"), None)

    if io_h.exists():
        h_src = io_h.read_text(encoding="utf-8")
        if "WIIMOTE_SWING_DOWN" not in h_src:
            h_src = h_src.replace(
                "  CLASSIC_RIGHT_STICK_Y = 55,",
                "  CLASSIC_RIGHT_STICK_Y = 55,\n"
                "  WIIMOTE_SWING_DOWN = 56,\n"
                "  WIIMOTE_SWING_LEFT = 57,\n"
                "  WIIMOTE_SHAKE_X = 58,\n"
                "  NUNCHUK_SWING_DOWN = 59,\n"
                "  NUNCHUK_SWING_LEFT = 60,\n"
                "  WIIMOTE_SWING_FORWARD = 61,",
                1,
            )
            h_src = h_src.replace(
                "  LAST_WII_CONTROL = CLASSIC_RIGHT_STICK_Y,",
                "  LAST_WII_CONTROL = WIIMOTE_SWING_FORWARD,",
                1,
            )
            io_h.write_text(h_src, encoding="utf-8")
            print("Patched InputOverrider.h with Wii motion ControlIDs.")

    if io_cpp.exists():
        c_src = io_cpp.read_text(encoding="utf-8")
        if "WIIMOTE_SWING_DOWN" not in c_src:
            c_src = c_src.replace(
                "    {{WiimoteEmu::Wiimote::DPAD_GROUP, DIRECTION_RIGHT}, ControlID::WIIMOTE_DPAD_RIGHT},",
                "    {{WiimoteEmu::Wiimote::DPAD_GROUP, DIRECTION_RIGHT}, ControlID::WIIMOTE_DPAD_RIGHT},\n"
                '    {{"Swing", DIRECTION_DOWN}, ControlID::WIIMOTE_SWING_DOWN},\n'
                '    {{"Swing", "Forward"}, ControlID::WIIMOTE_SWING_FORWARD},\n'
                '    {{"Swing", DIRECTION_LEFT}, ControlID::WIIMOTE_SWING_LEFT},\n'
                '    {{"Shake", "X"}, ControlID::WIIMOTE_SHAKE_X},',
                1,
            )
            nunchuk_target = (
                "    {{WiimoteEmu::Nunchuk::BUTTONS_GROUP, WiimoteEmu::Nunchuk::Z_BUTTON},\n"
                "     ControlID::NUNCHUK_Z_BUTTON},"
            )
            c_src = c_src.replace(
                nunchuk_target,
                nunchuk_target + "\n"
                '    {{"Swing", DIRECTION_DOWN}, ControlID::NUNCHUK_SWING_DOWN},\n'
                '    {{"Swing", DIRECTION_LEFT}, ControlID::NUNCHUK_SWING_LEFT},',
                1,
            )
            io_cpp.write_text(c_src, encoding="utf-8")
            print("Patched InputOverrider.cpp with Wii motion mappings.")

    if io_kt and io_kt.exists():
        k_src = io_kt.read_text(encoding="utf-8")
        if "WIIMOTE_SWING_DOWN" not in k_src:
            k_src = k_src.replace(
                "        const val CLASSIC_RIGHT_STICK_Y = 55",
                "        const val CLASSIC_RIGHT_STICK_Y = 55\n"
                "        const val WIIMOTE_SWING_DOWN = 56\n"
                "        const val WIIMOTE_SWING_LEFT = 57\n"
                "        const val WIIMOTE_SHAKE_X = 58\n"
                "        const val NUNCHUK_SWING_DOWN = 59\n"
                "        const val NUNCHUK_SWING_LEFT = 60\n"
                "        const val WIIMOTE_SWING_FORWARD = 61",
                1,
            )
            io_kt.write_text(k_src, encoding="utf-8")
            print("Patched InputOverrider.kt with Wii motion constants.")


def patch_wii_motion_dynamics() -> None:
    """Wire InputOverrideFunction into Force/Shake and EmulateSwing/EmulateShake."""
    force_h = DOLPHIN / "Source/Core/InputCommon/ControllerEmu/ControlGroup/Force.h"
    force_cpp = DOLPHIN / "Source/Core/InputCommon/ControllerEmu/ControlGroup/Force.cpp"
    dyn_h = DOLPHIN / "Source/Core/Core/HW/WiimoteEmu/Dynamics.h"
    dyn_cpp = DOLPHIN / "Source/Core/Core/HW/WiimoteEmu/Dynamics.cpp"
    wiimote_cpp = DOLPHIN / "Source/Core/Core/HW/WiimoteEmu/WiimoteEmu.cpp"
    nunchuk_cpp = DOLPHIN / "Source/Core/Core/HW/WiimoteEmu/Extension/Nunchuk.cpp"

    if force_h.exists():
        fh = force_h.read_text(encoding="utf-8")
        if "InputOverrideFunction& override_func" not in fh:
            fh = fh.replace(
                "  StateData GetState(bool adjusted = true) const;",
                "  StateData GetState(bool adjusted = true) const;\n"
                "  StateData GetState(bool adjusted, const InputOverrideFunction& override_func) const;",
            )
            force_h.write_text(fh, encoding="utf-8")
            print("Patched Force.h with InputOverrideFunction GetState overloads.")

    if force_cpp.exists():
        fc = force_cpp.read_text(encoding="utf-8")
        if "InputOverrideFunction& override_func" not in fc:
            old_force_get = """Force::StateData Force::GetState(bool adjusted) const
{
  const auto state = GetReshapableState(adjusted);
  ControlState z = controls[4]->GetState() - controls[5]->GetState();

  if (adjusted)
  {
    // Apply deadzone to z and scale.
    z = ApplyDeadzone(z, GetDeadzonePercentage()) * GetMaxDistance();
  }

  return {float(state.x), float(state.y), float(z)};
}"""
            new_force_get = old_force_get + """

Force::StateData Force::GetState(bool adjusted, const InputOverrideFunction& override_func) const
{
  if (!override_func)
    return GetState(adjusted);

  auto read_ctrl = [&](const auto& ctrl) -> ControlState {
    ControlState state = ctrl->GetState();
    if (const auto ov = override_func(name, ctrl->name, state))
      state = *ov;
    return state;
  };

  const ControlState y_raw = read_ctrl(controls[0]) - read_ctrl(controls[1]);
  const ControlState x_raw = read_ctrl(controls[3]) - read_ctrl(controls[2]);
  const ReshapeData state = adjusted ? Reshape(x_raw, y_raw) : ReshapeData{x_raw, y_raw};
  ControlState z = read_ctrl(controls[4]) - read_ctrl(controls[5]);

  if (adjusted)
  {
    z = ApplyDeadzone(z, GetDeadzonePercentage()) * GetMaxDistance();
  }

  return {float(state.x), float(state.y), float(z)};
}"""
            assert old_force_get in fc, "Force::GetState target not found in Force.cpp"
            fc = fc.replace(old_force_get, new_force_get, 1)

            old_shake_get = """Shake::StateData Shake::GetState(bool adjusted) const
{
  const float x = controls[0]->GetState();
  const float y = controls[1]->GetState();
  const float z = controls[2]->GetState();

  StateData result = {x, y, z};

  // FYI: Unadjusted values are used in UI.
  if (adjusted)
    for (auto& c : result.data)
      c = ApplyDeadzone(c, GetDeadzone());

  return result;
}"""
            new_shake_get = old_shake_get + """

Shake::StateData Shake::GetState(bool adjusted, const InputOverrideFunction& override_func) const
{
  if (!override_func)
    return GetState(adjusted);

  auto read_ctrl = [&](const auto& ctrl) -> float {
    ControlState state = ctrl->GetState();
    if (const auto ov = override_func(name, ctrl->name, state))
      state = *ov;
    return static_cast<float>(state);
  };

  StateData result = {read_ctrl(controls[0]), read_ctrl(controls[1]), read_ctrl(controls[2])};
  if (adjusted)
    for (auto& c : result.data)
      c = ApplyDeadzone(c, GetDeadzone());

  return result;
}"""
            assert old_shake_get in fc, "Shake::GetState target not found in Force.cpp"
            fc = fc.replace(old_shake_get, new_shake_get, 1)
            force_cpp.write_text(fc, encoding="utf-8")
            print("Patched Force.cpp with InputOverrideFunction support for Force and Shake.")

    if dyn_h.exists():
        dh = dyn_h.read_text(encoding="utf-8")
        if "ControllerEmu::Force* swing_group, float time_elapsed);" in dh:
            dh = dh.replace(
                "void EmulateShake(PositionalState* state, ControllerEmu::Shake* shake_group, float time_elapsed);",
                "void EmulateShake(PositionalState* state, ControllerEmu::Shake* shake_group, float time_elapsed,\n"
                "                  const ControllerEmu::InputOverrideFunction& override_func = {});",
                1,
            )
            dh = dh.replace(
                "void EmulateSwing(MotionState* state, ControllerEmu::Force* swing_group, float time_elapsed);",
                "void EmulateSwing(MotionState* state, ControllerEmu::Force* swing_group, float time_elapsed,\n"
                "                  const ControllerEmu::InputOverrideFunction& override_func = {});",
                1,
            )
            dyn_h.write_text(dh, encoding="utf-8")
            print("Patched Dynamics.h with override_func parameters for EmulateShake/EmulateSwing.")

    if dyn_cpp.exists():
        dc = dyn_cpp.read_text(encoding="utf-8")
        if "shake_group->GetState(true, override_func)" not in dc:
            dc = dc.replace(
                "void EmulateShake(PositionalState* state, ControllerEmu::Shake* const shake_group,\n"
                "                  float time_elapsed)\n"
                "{\n"
                "  auto target_position = shake_group->GetState() * float(shake_group->GetIntensity() / 2);",
                "void EmulateShake(PositionalState* state, ControllerEmu::Shake* const shake_group,\n"
                "                  float time_elapsed, const ControllerEmu::InputOverrideFunction& override_func)\n"
                "{\n"
                "  auto target_position =\n"
                "      shake_group->GetState(true, override_func) * float(shake_group->GetIntensity() / 2);",
                1,
            )
            dc = dc.replace(
                "void EmulateSwing(MotionState* state, ControllerEmu::Force* swing_group, float time_elapsed)\n"
                "{\n"
                "  const auto input_state = swing_group->GetState();",
                "void EmulateSwing(MotionState* state, ControllerEmu::Force* swing_group, float time_elapsed,\n"
                "                  const ControllerEmu::InputOverrideFunction& override_func)\n"
                "{\n"
                "  const auto input_state = swing_group->GetState(true, override_func);",
                1,
            )
            dc = dc.replace(
                "  const float max_distance = swing_group->GetMaxDistance();",
                "  const float max_distance = swing_group->GetMaxDistance() * (override_func ? 1.5f : 1.0f);",
                1,
            )
            dc = dc.replace(
                "      Common::Vec3{1, 1, 1} * float(swing_group->GetSpeed()), target_dist / max_distance);",
                "      Common::Vec3{1, 1, 1} * float(swing_group->GetSpeed() * (override_func ? 0.65 : 1.0)), target_dist / max_distance);",
                1,
            )
            dyn_cpp.write_text(dc, encoding="utf-8")
            print("Patched Dynamics.cpp to forward override_func into Shake/Force::GetState.")

    if wiimote_cpp.exists():
        wc = wiimote_cpp.read_text(encoding="utf-8")
        if "m_swing, 1.f / ::Wiimote::UPDATE_FREQ, m_input_override_function" not in wc:
            wc = wc.replace(
                "EmulateSwing(&m_swing_state, m_swing, 1.f / ::Wiimote::UPDATE_FREQ);",
                "EmulateSwing(&m_swing_state, m_swing, 1.f / ::Wiimote::UPDATE_FREQ, m_input_override_function);",
                1,
            )
            wc = wc.replace(
                "EmulateShake(&m_shake_state, m_shake, 1.f / ::Wiimote::UPDATE_FREQ);",
                "EmulateShake(&m_shake_state, m_shake, 1.f / ::Wiimote::UPDATE_FREQ, m_input_override_function);",
                1,
            )
            wiimote_cpp.write_text(wc, encoding="utf-8")
            print("Patched WiimoteEmu.cpp to pass m_input_override_function to EmulateSwing/EmulateShake.")

    if nunchuk_cpp.exists():
        nc = nunchuk_cpp.read_text(encoding="utf-8")
        if "m_swing, 1.f / ::Wiimote::UPDATE_FREQ, m_input_override_function" not in nc:
            nc = nc.replace(
                "EmulateSwing(&m_swing_state, m_swing, 1.f / ::Wiimote::UPDATE_FREQ);",
                "EmulateSwing(&m_swing_state, m_swing, 1.f / ::Wiimote::UPDATE_FREQ, m_input_override_function);",
                1,
            )
            nc = nc.replace(
                "EmulateShake(&m_shake_state, m_shake, 1.f / ::Wiimote::UPDATE_FREQ);",
                "EmulateShake(&m_shake_state, m_shake, 1.f / ::Wiimote::UPDATE_FREQ, m_input_override_function);",
                1,
            )
            nunchuk_cpp.write_text(nc, encoding="utf-8")
            print("Patched Nunchuk.cpp to pass m_input_override_function to EmulateSwing/EmulateShake.")


def main() -> None:
    stage_wrapper_files()
    generate_launch_helper()
    generate_gpu_driver_helper()
    patch_emulation_hud_toggle()
    patch_native_memory_reader()
    patch_cmake_xdelta3()
    patch_input_overlay_dynamic_hud()
    patch_manifest()
    patch_wii_motion_overrider()
    patch_wii_motion_dynamics()
    configure_side_by_side_package()


if __name__ == "__main__":
    main()