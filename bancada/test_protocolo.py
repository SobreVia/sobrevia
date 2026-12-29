import unittest
import protocolo as p


class T(unittest.TestCase):
    def test_pedaco_unico(self):
        self.assertEqual(p.pedacos(b"abc", 0, 23), [b"\x00\xc0\x00abc"])

    def test_varios_pedacos(self):
        c = p.pedacos(bytes(range(40)), 3, 23)
        self.assertEqual([x[1] for x in c], [0x03, 0x43, 0x83])
        self.assertEqual([x[2] for x in c], [0, 1, 2])
        self.assertEqual(b"".join(x[3:] for x in c), bytes(range(40)))
        self.assertTrue(all(len(x) <= 20 for x in c))

    def test_chamada(self):
        self.assertEqual(p.chamada("A").hex(), "0300000000004100000002")
        self.assertEqual(p.fim_chamada().hex(), "030300000000")

    def test_notificacao(self):
        self.assertEqual(p.notificacao("A", "B", "G"), b"\xfa\0\0\0\0\x01\0A\0B\0G\0")

    def test_musica(self):
        self.assertEqual(p.musica("A", "B"), b"\x0b\x01\0\0\0A\0B\0")

    def test_vibracao(self):
        self.assertEqual(p.vibracao_chamada([(1, 1000)]).hex(), "2001410100e803")


if __name__ == "__main__":
    unittest.main()
