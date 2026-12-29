"""Prepare real, compile-only optional CPU contracts without changing runtime mods."""
from pathlib import Path
import hashlib
import os
import re
import urllib.request
import zipfile

ROOT = Path(__file__).resolve().parents[2]
LIBS = ROOT / "libs"
ARTIFACTS = (
    ("neoecoae-26.3.3.jar", "NEOECO_API_JAR_URL",
     "https://cdn.modrinth.com/data/udZtKfzP/versions/AG9FG3c0/neoecoae-26.3.3.jar",
     "1bb337bc58c6645fa4cf64eb01d40e562352e50e2b308403bcc0473ab930d652",
     "cn/dancingsnow/neoecoae/crafting/ECOProcessingComponentMatching$Scope.class"),
    ("thunderbolt-2.1.0-alpha+26.1.2.jar", "THUNDERBOLT_API_JAR_URL",
     "https://github.com/AE2-Lightning-Tech-Reborn/Thunderbolt-Core-Reborn/releases/download/2.1.0-alpha%2B26.1.2/thunderbolt-2.1.0-alpha%2B26.1.2.jar",
     "790905acce9c08affbc316ae6e17dd6781c3bec612ab364d8535647ce2dfebac",
     "com/moakiee/thunderbolt/api/crafting/batch/IBatchCraftingProvider.class"),
)


def validate(path, required_class):
    with zipfile.ZipFile(path) as jar:
        if required_class not in jar.namelist():
            raise RuntimeError(f"{path.name} does not provide {required_class}")
        if required_class.startswith("cn/dancingsnow/neoecoae/"):
            metadata = jar.read("META-INF/neoforge.mods.toml").decode("utf-8")
            if not re.search(r'(?m)^\s*modId\s*=\s*"neoecoae"\s*(?:#.*)?$', metadata) or not re.search(
                    r'(?m)^\s*version\s*=\s*"26\.3\.3"\s*(?:#.*)?$', metadata):
                raise RuntimeError(f"{path.name} must be the real Neo ECO AE Extension 26.3.3 JAR")


def main():
    LIBS.mkdir(exist_ok=True)
    for filename, variable, default_url, expected_hash, required_class in ARTIFACTS:
        target = LIBS / filename
        if target.is_file():
            validate(target, required_class)
            print(f"Using local optional API: {filename}")
            continue
        url = os.environ.get(variable) or default_url
        temporary = target.with_suffix(".download")
        try:
            request = urllib.request.Request(url, headers={"User-Agent": "OmniSequence-build"})
            with urllib.request.urlopen(request, timeout=60) as response:
                temporary.write_bytes(response.read())
            if expected_hash and url == default_url and hashlib.sha256(temporary.read_bytes()).hexdigest() != expected_hash:
                raise RuntimeError(f"Unexpected SHA256 for {filename}")
            validate(temporary, required_class)
            temporary.replace(target)
        finally:
            temporary.unlink(missing_ok=True)
        print(f"Prepared compile-only API: {filename}")


if __name__ == "__main__":
    main()
