"""Check the compiled Bazaar APK for its single release certificate pin."""
import re
import sys
import zipfile

TEST_CERT = b"e6f4df44b118356e63064bb4029e5c81f6f6ce6a02b77889d60f8c2f5dc1fe5f"


def verify(apk, fingerprint):
    pin = fingerprint.encode("ascii")
    if not re.fullmatch(b"[0-9a-f]{64}", pin) or pin == TEST_CERT:
        raise ValueError("Expected an independent SHA-256 certificate")
    isolated = bytes([64]) + pin + b"\0"  # DEX string_data_item for exactly 64 ASCII characters.
    found = False
    with zipfile.ZipFile(apk) as archive:
        for name in archive.namelist():
            if not re.fullmatch(r"classes(?:[2-9]|[1-9]\d+)?\.dex", name):
                continue
            dex = archive.read(name)
            if TEST_CERT in dex or pin + b"," in dex or b"," + pin in dex:
                raise ValueError("Unexpected test certificate or certificate list in bytecode")
            found |= isolated in dex
    if not found:
        raise ValueError("Release pin absent from compiled bytecode")


if __name__ == "__main__":
    verify(sys.argv[1], sys.argv[2])
