import contextlib
import io
import stat
import tempfile
import unittest
from pathlib import Path
from unittest import mock

import pegar_chave as k
from huami_token.models import Device

MAC, CHAVE = "AA:BB:CC:DD:EE:FF", "0123456789abcdef" * 2


class T(unittest.TestCase):
    def test_escolher(self):
        self.assertEqual(k.escolher([Device(MAC.lower(), True, "0x" + CHAVE)], MAC), CHAVE)
        with self.assertRaises(SystemExit):
            k.escolher([Device(MAC, True, "??")], MAC)
        with self.assertRaises(SystemExit):
            k.escolher([Device("11:22:33:44:55:66", True, CHAVE)], MAC)

    def test_salvar_privado(self):
        with tempfile.TemporaryDirectory() as d:
            k.salvar(CHAVE, Path(d))
            f = Path(d) / "auth_key.txt"
            self.assertEqual(f.read_text().strip(), CHAVE)
            self.assertEqual(stat.S_IMODE(f.stat().st_mode), 0o600)

    def test_senha_nao_vaza(self):
        saida = io.StringIO()
        resposta = mock.Mock(status_code=401)
        with mock.patch("huami_token.zepp.requests.post", return_value=resposta), \
                contextlib.redirect_stdout(saida), contextlib.redirect_stderr(saida):
            with self.assertRaises(k.HuamiTokenError):
                k.ZeppSession("a@b.c", "SENHA-SECRETA").login()
        self.assertNotIn("SENHA-SECRETA", saida.getvalue())


if __name__ == "__main__":
    unittest.main()
