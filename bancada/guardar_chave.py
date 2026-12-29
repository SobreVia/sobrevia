"""Move a chave baixada pelo navegador para ~/.config/miband5, sem mostra-la."""
import re
from pathlib import Path

from pegar_chave import CFG, salvar


def importar(pastas, destino: Path = CFG) -> Path:
    arqs = [a for p in pastas if p.is_dir() for a in p.glob("miband5_chave*.txt")]
    if not arqs:
        raise SystemExit("Nao achei miband5_chave.txt na pasta Downloads.")
    novo = max(arqs, key=lambda a: a.stat().st_mtime)
    chave = novo.read_text().strip().lower()
    if not re.fullmatch(r"[0-9a-f]{32}", chave):
        raise SystemExit(f"{novo.name} nao tem uma chave valida.")
    salvar(chave, destino)
    novo.unlink()  # ja copiada; nao deixar a chave solta em Downloads
    return destino / "auth_key.txt"


if __name__ == "__main__":
    print("Chave salva com sucesso em", importar([Path.home() / "Downloads", Path.home() / "Transferências"]))
