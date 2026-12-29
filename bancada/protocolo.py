"""Montagem dos comandos da Mi Band 5 (sem Bluetooth, testavel).

Formatos conferidos no Gadgetbridge (HuamiSupport). Este projeto NAO envia firmware.
"""
import struct

TIPO_NOTIFICACAO, TIPO_CONFIG, TIPO_MUSICA = 0, 2, 3


def pedacos(dados: bytes, tipo: int, mtu: int) -> list[bytes]:
    """Divide para a caracteristica 0020: cabecalho [0, flags|tipo, contador]."""
    maximo = mtu - 6
    if maximo < 1:
        raise ValueError("MTU pequeno demais")
    partes = [dados[i:i + maximo] for i in range(0, len(dados), maximo)]
    saida = []
    for n, parte in enumerate(partes):
        flags = 0
        if n == len(partes) - 1:
            flags = 0x80 | (0x40 if n == 0 else 0)
        elif n > 0:
            flags = 0x40
        saida.append(bytes([0, flags | tipo, n & 0xFF]) + parte)
    return saida


def notificacao(titulo: str, texto: str, app: str = "GPS") -> bytes:
    msg = f"{titulo}\0{texto}".encode()
    return bytes([0xFA, 0, 0, 0, 0, 1, 0]) + msg + b"\0" + app.encode() + b"\0"


def chamada(texto: str) -> bytes:
    return bytes([3, 0, 0, 0, 0, 0]) + texto.encode() + bytes([0, 0, 0, 2])


def fim_chamada() -> bytes:
    return bytes([3, 3, 0, 0, 0, 0])


def musica(artista: str, faixa: str, tocando: bool = True) -> bytes:
    flags = 0x01 | (0x02 if artista else 0) | (0x08 if faixa else 0)
    corpo = bytes([flags, int(tocando), 0, 0, 0])
    for t in (artista, faixa):
        if t:
            corpo += t.encode() + b"\0"
    return corpo


def volume(v: int) -> bytes:
    return bytes([0x40, v])


def vibracao_chamada(pares_ms: list[tuple[int, int]]) -> bytes:
    """Padrao (liga, desliga) das chamadas. Fica GRAVADO na pulseira."""
    corpo = bytes([0x20, 0x01, 0x40 | len(pares_ms)])
    for liga, desliga in pares_ms:
        corpo += struct.pack("<HH", liga, desliga)
    return corpo
