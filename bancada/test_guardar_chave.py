import tempfile
import unittest
from pathlib import Path

import guardar_chave as g


class T(unittest.TestCase):
    def test_importar(self):
        with tempfile.TemporaryDirectory() as a, tempfile.TemporaryDirectory() as b:
            origem = Path(a) / "miband5_chave.txt"
            with self.assertRaises(SystemExit):
                g.importar([Path(a)], Path(b))
            origem.write_text("invalida")
            with self.assertRaises(SystemExit):
                g.importar([Path(a)], Path(b))
            self.assertTrue(origem.exists())
            origem.write_text("AB" * 16 + "\n")
            self.assertEqual(g.importar([Path(a)], Path(b)).read_text().strip(), "ab" * 16)
            self.assertFalse(origem.exists())


if __name__ == "__main__":
    unittest.main()
