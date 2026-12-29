"""Teste de bancada: qual tela da Mi Band 5 fica acesa? Veja README.md."""
import argparse
import asyncio
import re
import time
from pathlib import Path

from bleak import BleakClient, BleakScanner
from cryptography.hazmat.primitives.ciphers import Cipher, algorithms, modes

import protocolo as p

CFG = Path.home() / ".config/miband5"   # fora do NAS: a chave controla a pulseira
H = "0000{}-0000-3512-2118-0009af100700"
AUTH, CHUNK, EVENTO = H.format("0009"), H.format("0020"), H.format("0010")
PASSOS = ["500 m", "400 m", "300 m", "200 m", "100 m", "50 m", "AGORA"]


def ler(nome: str, padrao: str) -> str:
    arq = CFG / nome
    if not arq.exists():
        raise SystemExit(f"Falta o arquivo {arq} (veja README.md)")
    txt = arq.read_text().strip().removeprefix("0x")
    if not re.fullmatch(padrao, txt):
        raise SystemExit(f"Conteudo invalido em {arq}")
    return txt


async def procurar() -> None:
    achados = await BleakScanner.discover(timeout=15, return_adv=True)
    bandas = [(d, a) for d, a in achados.values() if "band" in (a.local_name or d.name or "").lower()]
    for d, a in bandas:
        print(f"{d.address}  {a.local_name or d.name}  sinal {a.rssi} dBm")
    if not bandas:
        print(f"Nenhuma pulseira entre {len(achados)} aparelhos. "
              "Desligue o Bluetooth do celular e acenda a tela dela.")


async def autenticar(c: BleakClient, chave: bytes) -> None:
    fila: asyncio.Queue[bytes] = asyncio.Queue()
    await c.start_notify(AUTH, lambda _c, d: fila.put_nowait(bytes(d)))

    async def esperar(cmd: int) -> bytes:
        while True:
            r = await asyncio.wait_for(fila.get(), 15)
            if r[:2] == bytes([0x10, cmd]):
                return r

    await c.write_gatt_char(AUTH, b"\x02\x00", response=False)
    r = await esperar(2)
    if len(r) < 19:
        raise SystemExit(f"Resposta inesperada: {r.hex()}")
    enc = Cipher(algorithms.AES(chave), modes.ECB()).encryptor()
    await c.write_gatt_char(AUTH, b"\x03\x00" + enc.update(r[3:19]), response=False)
    r = await esperar(3)
    if r[2] != 1:
        raise SystemExit("Chave recusada pela pulseira.")
    await c.stop_notify(AUTH)


async def rodar(teste: str, intervalo: float) -> None:
    chave = bytes.fromhex(ler("auth_key.txt", r"[0-9a-fA-F]{32}"))
    mac = ler("mac.txt", r"(?:[0-9a-fA-F]{2}:){5}[0-9a-fA-F]{2}")
    disp = await BleakScanner.find_device_by_address(mac, timeout=20)
    if disp is None:
        raise SystemExit("Pulseira nao encontrada. Desligue o Bluetooth do celular e acenda a tela.")
    async with BleakClient(disp, timeout=20) as c:
        await autenticar(c, chave)
        print("Conectado e autenticado.")
        inicio = time.monotonic()

        async def enviar(dados: bytes, tipo: int) -> None:
            for parte in p.pedacos(dados, tipo, c.mtu_size):
                await c.write_gatt_char(CHUNK, parte, response=False)

        async def passos(funcao, tipo: int) -> None:
            for d in PASSOS:
                print(f"{time.monotonic() - inicio:5.1f}s  enviado: {d}")
                await enviar(funcao(d), tipo)
                await asyncio.sleep(intervalo)

        if teste == "notificacao":
            await passos(lambda d: p.notificacao(f"→ {d}", "Rua Teste"), p.TIPO_NOTIFICACAO)
        elif teste == "chamada":
            try:
                await passos(lambda d: p.chamada(f"→ {d} Rua Teste"), p.TIPO_NOTIFICACAO)
            finally:
                if c.is_connected:
                    await enviar(p.fim_chamada(), p.TIPO_NOTIFICACAO)
        elif teste == "musica":
            aberta = asyncio.Event()

            def evento(_c, d) -> None:
                print("evento da pulseira:", bytes(d).hex())
                if bytes(d[:2]) == b"\xfe\xe0":
                    aberta.set()

            await c.start_notify(EVENTO, evento)
            print("Abra a tela de MUSICA na pulseira (60 s)...")
            try:
                await asyncio.wait_for(aberta.wait(), 60)
            except TimeoutError:
                raise SystemExit("A pulseira nao avisou que a tela de musica abriu.")
            await enviar(p.volume(50), p.TIPO_MUSICA)
            await passos(lambda d: p.musica("Rua Teste", f"→ {d}"), p.TIPO_MUSICA)
    print("Fim.")


if __name__ == "__main__":
    a = argparse.ArgumentParser()
    a.add_argument("acao", choices=["procurar", "notificacao", "chamada", "musica"])
    a.add_argument("--intervalo", type=float, default=4, help="segundos entre envios")
    o = a.parse_args()
    asyncio.run(procurar() if o.acao == "procurar" else rodar(o.acao, o.intervalo))
