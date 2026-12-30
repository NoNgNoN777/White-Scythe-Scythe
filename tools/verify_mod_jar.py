#!/usr/bin/env python3
"""
Post-build audit for White Scythe Core mod JAR.
Verifies required assets/metadata, strict UTF-8 JSON validity (no BOM), EN/TH lang parity,
optional PlayerAnimator bytecode isolation, and zero unexpected client-only leaks.
"""
from __future__ import annotations

import glob
import json
import os
import sys
import zipfile


REQUIRED_ENTRIES = (
    "META-INF/neoforge.mods.toml",
    "assets/white_scythe/lang/en_us.json",
    "assets/white_scythe/lang/th_th.json",
    "assets/white_scythe/player_animations/parry_stance.json",
    "assets/white_scythe/animations/item/white_scythe_dormant.animation.json",
    "assets/white_scythe/animations/item/white_scythe_07.animation.json",
    "assets/white_scythe/animations/item/white_scythe_transcendent.animation.json",
    "magic/whitescythe/WhiteScytheCore.class",
    "magic/whitescythe/network/ParryRequestPayload.class",
    "magic/whitescythe/network/DomainStrikePayload.class",
    "magic/whitescythe/client/ParryPlayerAnimator.class",
)

# Non-client-package classes allowed to reference net/minecraft/client/*
ALLOWED_CLIENT_REF_CLASSES = {
    "magic/whitescythe/WhiteScytheCore$ClientModEvents.class",
    "magic/whitescythe/item/WhiteScytheItem$1.class",
}


def read_gradle_props() -> dict[str, str]:
    props: dict[str, str] = {}
    if os.path.isfile("gradle.properties"):
        with open("gradle.properties", encoding="utf-8") as fh:
            for line in fh:
                line = line.strip()
                if not line or line.startswith("#") or "=" not in line:
                    continue
                key, val = line.split("=", 1)
                props[key.strip()] = val.strip()
    return props


def find_jar(arg: str | None) -> str:
    if arg:
        return arg
    props = read_gradle_props()
    archive = props.get("mod_archive_name", "white-scythe-core")
    version = props.get("mod_version")
    if version:
        exact = os.path.join("build", "libs", f"{archive}-{version}.jar")
        if os.path.isfile(exact):
            return exact
        raise SystemExit(f"Expected built JAR for gradle.properties version {version}: {exact} (not found)")
    candidates = [
        p
        for p in sorted(glob.glob(os.path.join("build", "libs", f"{archive}-*.jar")))
        if not p.endswith(("-sources.jar", "-javadoc.jar"))
    ]
    if len(candidates) != 1:
        raise SystemExit(f"Expected exactly 1 mod JAR in build/libs/, found {len(candidates)}: {candidates}")
    return candidates[0]


def main() -> int:
    jar_path = find_jar(sys.argv[1] if len(sys.argv) > 1 else None)
    errors: list[str] = []

    with zipfile.ZipFile(jar_path, "r") as zf:
        names = set(zf.namelist())

        for req in REQUIRED_ENTRIES:
            if req not in names:
                errors.append(f"Missing required entry: {req}")

        # 1. Validate every JSON file parses cleanly without UTF-8 BOM
        json_files = sorted(n for n in names if n.endswith(".json"))
        for jf in json_files:
            raw = zf.read(jf)
            if raw.startswith(b"\xef\xbb\xbf"):
                errors.append(f"UTF-8 BOM found in JSON: {jf}")
            try:
                json.loads(raw.decode("utf-8"))
            except Exception as exc:
                errors.append(f"Invalid JSON {jf}: {exc}")

        # 2. Verify EN / TH language key parity
        if "assets/white_scythe/lang/en_us.json" in names and "assets/white_scythe/lang/th_th.json" in names:
            en = json.loads(zf.read("assets/white_scythe/lang/en_us.json").decode("utf-8"))
            th = json.loads(zf.read("assets/white_scythe/lang/th_th.json").decode("utf-8"))
            only_en = sorted(set(en) - set(th))
            only_th = sorted(set(th) - set(en))
            if only_en:
                errors.append(f"Keys present in en_us.json but missing in th_th.json: {only_en}")
            if only_th:
                errors.append(f"Keys present in th_th.json but missing in en_us.json: {only_th}")

        # 3. Verify neoforge.mods.toml has no unexpanded Gradle placeholders
        if "META-INF/neoforge.mods.toml" in names:
            toml_text = zf.read("META-INF/neoforge.mods.toml").decode("utf-8")
            if "${" in toml_text:
                errors.append("Unexpanded ${...} placeholder found in META-INF/neoforge.mods.toml")

        # 4. Verify optional PlayerAnimator bytecode isolation & dedicated-server client safety
        kosmx_classes: list[str] = []
        client_leaks: list[str] = []
        for entry in sorted(n for n in names if n.endswith(".class")):
            data = zf.read(entry)
            if b"dev/kosmx/playerAnim" in data:
                kosmx_classes.append(entry)
            if (
                not entry.startswith("magic/whitescythe/client/")
                and entry not in ALLOWED_CLIENT_REF_CLASSES
                and b"net/minecraft/client/" in data
            ):
                client_leaks.append(entry)

        if kosmx_classes != ["magic/whitescythe/client/ParryPlayerAnimator.class"]:
            errors.append(f"PlayerAnimator bytecode not isolated to ParryPlayerAnimator: {kosmx_classes}")
        if client_leaks:
            errors.append(f"Unexpected net/minecraft/client/* references in common/server classes: {client_leaks}")

    if errors:
        print(f"JAR AUDIT FAILED for {jar_path}:", file=sys.stderr)
        for err in errors:
            print(f"  - {err}", file=sys.stderr)
        return 1

    size = os.path.getsize(jar_path)
    print(
        f"JAR AUDIT PASS: {jar_path} ({size:,} bytes), "
        f"{len(json_files)} JSON files OK, EN/TH parity OK, "
        f"PlayerAnimator isolated, 0 client leaks"
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
