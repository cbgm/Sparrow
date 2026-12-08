"""Tests of control_plane_vouches.py: python3 -m unittest test_control_plane_vouches (in server/installer/app)."""
import base64
import hashlib
import json
from pathlib import Path
import tempfile
import unittest

from cryptography.hazmat.primitives import serialization
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey

import control_plane_vouches as vouches


def encode(value: bytes) -> str:
    return base64.urlsafe_b64encode(value).rstrip(b"=").decode("ascii")


def public_der(private: Ed25519PrivateKey) -> bytes:
    return private.public_key().public_bytes(serialization.Encoding.DER, serialization.PublicFormat.SubjectPublicKeyInfo)


def write_identity(folder: Path, private: Ed25519PrivateKey) -> Path:
    der_private = private.private_bytes(serialization.Encoding.DER, serialization.PrivateFormat.PKCS8,
                                        serialization.NoEncryption())
    path = folder / "registry.identity"
    # Java Properties escape '=' in values.
    path.write_text("publicKey=" + base64.b64encode(public_der(private)).decode().replace("=", "\\=") + "\n" +
                    "privateKey=" + base64.b64encode(der_private).decode().replace("=", "\\=") + "\n",
                    encoding="iso-8859-1")
    return path


class ControlPlaneVouchesTest(unittest.TestCase):
    def setUp(self):
        self.own = Ed25519PrivateKey.generate()
        self.other = Ed25519PrivateKey.generate()
        self.other_key = encode(public_der(self.other))

    def test_signed_vouch_verifies_with_the_voucher_key(self):
        with tempfile.TemporaryDirectory() as folder:
            identity = write_identity(Path(folder), self.own)
            count = vouches.publish(identity, Path(folder) / "out", "https://control-a.example.com",
                                    vouches.parse_vouches(f"https://control-b.example.com={self.other_key}"))
            self.assertEqual(count, 1)
            document = json.loads((Path(folder) / "out" / "control-plane-vouches.json").read_text())
            vouch = document["vouches"][0]
            payload = vouch["payload"]
            self.assertEqual(payload["subjectBaseUrl"], "https://control-b.example.com")
            self.assertEqual(payload["subjectControlPlaneId"], hashlib.sha256(public_der(self.other)).hexdigest())
            self.assertEqual(payload["voucherControlPlaneId"], hashlib.sha256(public_der(self.own)).hexdigest())
            self.assertEqual(payload["validUntilEpochMilliseconds"] - payload["issuedAtEpochMilliseconds"],
                             vouches.VALIDITY_MS)
            signature = base64.urlsafe_b64decode(vouch["signature"] + "==")
            self.own.public_key().verify(signature, vouches.VOUCH_DOMAIN + vouches._canonical(payload))
            identity_document = json.loads((Path(folder) / "out" / "control-plane-identity.json").read_text())
            self.assertEqual(identity_document["baseUrl"], "https://control-a.example.com")
            self.assertEqual(identity_document["publicKey"], encode(public_der(self.own)))

    def test_empty_list_publishes_no_vouches(self):
        with tempfile.TemporaryDirectory() as folder:
            identity = write_identity(Path(folder), self.own)
            self.assertEqual(vouches.publish(identity, Path(folder), "", []), 0)
            document = json.loads((Path(folder) / "control-plane-vouches.json").read_text())
            self.assertEqual(document["vouches"], [])

    def test_a_plane_cannot_vouch_for_itself(self):
        with tempfile.TemporaryDirectory() as folder:
            identity = write_identity(Path(folder), self.own)
            own_key = encode(public_der(self.own))
            with self.assertRaises(vouches.VouchError):
                vouches.publish(identity, Path(folder), "", vouches.parse_vouches(f"https://control-a.example.com={own_key}"))

    def test_invalid_entries_are_rejected(self):
        for entry in ("https://control-b.example.com",
                      f"http://control-b.example.com={self.other_key}",
                      f"https://control-b.example.com:8443={self.other_key}",
                      f"https://203.0.113.10={self.other_key}",
                      "https://control-b.example.com=not-a-key"):
            with self.assertRaises(vouches.VouchError, msg=entry):
                vouches.parse_vouches(entry)

    def test_entries_may_be_separated_by_lines_or_commas(self):
        second = encode(public_der(Ed25519PrivateKey.generate()))
        entries = vouches.parse_vouches(
            f" https://control-b.example.com/={self.other_key}\n,https://control-c.example.com={second};")
        self.assertEqual([origin for origin, _ in entries],
                         ["https://control-b.example.com", "https://control-c.example.com"])

    def test_add_and_remove_change_the_list_without_redeploying(self):
        third = encode(public_der(Ed25519PrivateKey.generate()))
        with tempfile.TemporaryDirectory() as folder:
            out = Path(folder)
            vouches.change_list(out, "add", f"https://control-b.example.com={self.other_key}")
            vouches.change_list(out, "add", f"https://control-c.example.com={third}")
            vouches.change_list(out, "remove", "https://control-b.example.com")
            self.assertEqual(vouches.merged("", vouches.read_list(out)), [("https://control-c.example.com", third)])
            with self.assertRaises(vouches.VouchError):
                vouches.change_list(out, "remove", "https://control-b.example.com")

    def test_environment_and_list_together(self):
        third = encode(public_der(Ed25519PrivateKey.generate()))
        entries = vouches.merged(f"https://control-b.example.com={self.other_key}",
                                 f"https://control-b.example.com={self.other_key}\nhttps://control-c.example.com={third}\n")
        self.assertEqual([origin for origin, _ in entries],
                         ["https://control-b.example.com", "https://control-c.example.com"])
        with self.assertRaises(vouches.VouchError):
            vouches.merged(f"https://control-b.example.com={self.other_key}", f"https://control-b.example.com={third}")

    def test_canonical_payload_matches_the_app(self):
        # The app builds exactly this string before checking the signature (ControlPlaneVouchVerifierTest).
        payload = {"issuedAtEpochMilliseconds": 1, "protocol": vouches.VOUCH_PROTOCOL,
                   "subjectBaseUrl": "https://control-b.example.com", "subjectControlPlaneId": "ab",
                   "subjectPublicKey": "KEY", "validUntilEpochMilliseconds": 2, "voucherControlPlaneId": "cd"}
        self.assertEqual(
            vouches._canonical(payload).decode(),
            '{"issuedAtEpochMilliseconds":1,"protocol":"sparrow-control-plane-vouch-v1",'
            '"subjectBaseUrl":"https://control-b.example.com","subjectControlPlaneId":"ab",'
            '"subjectPublicKey":"KEY","validUntilEpochMilliseconds":2,"voucherControlPlaneId":"cd"}')


if __name__ == "__main__":
    unittest.main()
