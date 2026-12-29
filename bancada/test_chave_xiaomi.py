import json
import unittest
from unittest import mock

import chave_xiaomi as x

TOKENS = {"app_token": "a", "login_token": "l", "user_id": "1"}


def resp(corpo, status=200):
    return mock.Mock(status_code=status, json=mock.Mock(return_value=corpo))


class T(unittest.TestCase):
    def test_codigo(self):
        self.assertEqual(x.codigo(" https://hm.xiaomi.com/watch.do?code=ABC&state=1 "), "ABC")
        for ruim in ("https://hm.xiaomi.com/watch.do", "https://exemplo.com/?code=ABC", "ABC"):
            with self.assertRaises(SystemExit):
                x.codigo(ruim)

    def test_login(self):
        with mock.patch.object(x.requests, "post", return_value=resp({"token_info": TOKENS})):
            self.assertEqual(x.entrar("c"), TOKENS)
        with mock.patch.object(x.requests, "post", return_value=resp({"error_code": "0106"}, 401)):
            with self.assertRaisesRegex(SystemExit, "0106"):
                x.entrar("c")

    def test_aparelhos_tenta_segundo_servidor(self):
        item = {"macAddress": "AA:BB", "activeStatus": 1, "additionalInfo": json.dumps({"auth_key": "k"})}
        with mock.patch.object(x.requests, "get", side_effect=[resp({"items": []}), resp({"items": [item]})]):
            self.assertEqual(x.aparelhos(TOKENS)[0].auth_key, "k")
        with mock.patch.object(x.requests, "get", return_value=resp({"items": []})):
            with self.assertRaises(SystemExit):
                x.aparelhos(TOKENS)


if __name__ == "__main__":
    unittest.main()
