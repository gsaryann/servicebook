"""Small smoke tests for the API's validation helpers."""
import os
import tempfile
import unittest

os.environ.setdefault("INTERNAL_BOT_SECRET", "test-secret-that-is-long-enough-for-tests-123456")
from main import normalize_phone


class PhoneNormalizationTests(unittest.TestCase):
    def test_russian_phone(self):
        self.assertEqual(normalize_phone("+7 (999) 123-45-67"), "9991234567")

    def test_eight_prefix(self):
        self.assertEqual(normalize_phone("8 999 123 45 67"), "9991234567")

    def test_invalid_phone_rejected(self):
        from fastapi import HTTPException
        with self.assertRaises(HTTPException):
            normalize_phone("12345")


if __name__ == "__main__":
    unittest.main()
