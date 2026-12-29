"""Busca a chave da SUA pulseira no Zepp Life entrando com a conta Xiaomi.

O login e feito no navegador, no site da Xiaomi: este programa nunca ve a senha.
Fluxo baseado no huami-token 0.7.0 (MIT). A chave nao e mostrada.
"""
import json
import urllib.parse
import uuid

import requests

from huami_token.models import Device
from pegar_chave import CFG, escolher, salvar

ENTRAR = ("https://account.xiaomi.com/oauth2/authorize?skip_confirm=false&client_id=2882303761517383915"
          "&pt=0&scope=1+6000+16001+20000&redirect_uri=https%3A%2F%2Fhm.xiaomi.com%2Fwatch.do"
          "&_locale=pt_BR&response_type=code")
LOGIN = "https://account.huami.com/v2/client/login"
SAIR = "https://account-us2.huami.com/v1/client/logout"
SERVIDORES = ("https://api-mifit-us2.huami.com", "https://api-mifit.huami.com")


def codigo(url: str) -> str:
    u = urllib.parse.urlparse(url.strip())
    valor = urllib.parse.parse_qs(u.query).get("code", [""])[0]
    if u.scheme != "https" or u.hostname != "hm.xiaomi.com" or not valor:
        raise SystemExit("Endereco errado: ele deve comecar com https://hm.xiaomi.com/watch.do e ter code=")
    return valor


def entrar(cod: str) -> dict:
    r = requests.post(LOGIN, timeout=20, allow_redirects=False, data={
        "dn": "account.huami.com,api-user.huami.com,api-mifit.huami.com",
        "app_version": "5.9.2-play_100355", "source": "com.huami.watch.hmwatchmanager",
        "country_code": "US", "device_id": str(uuid.uuid4()), "third_name": "mi-watch",
        "lang": "en", "device_model": "android_phone", "allow_registration": "false",
        "app_name": "com.huami.midong", "code": cod, "grant_type": "request_token"})
    try:
        d = r.json()
    except ValueError:
        d = {}
    t = d.get("token_info") or {}
    if not all(t.get(k) for k in ("app_token", "login_token", "user_id")):
        raise SystemExit(f"O servidor recusou o login (HTTP {r.status_code}, codigo {d.get('error_code', '?')}). "
                         "O endereco so vale uma vez e por pouco tempo: gere outro e tente de novo.")
    return t


def aparelhos(t: dict) -> list[Device]:
    falhas = []
    for s in SERVIDORES:
        r = requests.get(f"{s}/users/{urllib.parse.quote(str(t['user_id']))}/devices", timeout=20,
                         params={"enableMultiDevice": "true"}, headers={"apptoken": t["app_token"]})
        itens = r.json().get("items") if r.status_code == 200 else None
        if itens:
            return [Device.from_api_response(i) for i in itens]
        falhas.append(str(r.status_code))
    raise SystemExit(f"Entrei na conta, mas ela nao tem nenhuma pulseira (HTTP {', '.join(falhas)}).")


def main() -> None:
    mac = (CFG / "mac.txt").read_text().strip()
    print("1) Abra este endereco no navegador e entre com a conta Xiaomi:\n\n" + ENTRAR + "\n")
    print("2) No fim, a pagina pode dar erro ou ficar em branco. E normal.")
    print("3) Copie o endereco COMPLETO da barra do navegador e cole aqui.\n")
    t = entrar(codigo(input("Endereco: ")))
    try:
        salvar(escolher(aparelhos(t), mac))
        print(f"Chave salva com sucesso em {CFG / 'auth_key.txt'}")
    finally:
        try:
            requests.post(SAIR, data={"login_token": t["login_token"]}, timeout=10)
        except requests.RequestException:
            print("Aviso: nao consegui encerrar a sessao no servidor.")


if __name__ == "__main__":
    try:
        main()
    except (requests.RequestException, json.JSONDecodeError) as e:
        raise SystemExit(f"Falha ao falar com o servidor: {type(e).__name__}")
