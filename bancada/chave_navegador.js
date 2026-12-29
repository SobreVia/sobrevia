(async () => {
  const PULSEIRA = ""; // so se houver mais de uma na conta: "AA:BB:CC:DD:EE:FF"
  const ck = Object.fromEntries(document.cookie.split("; ").map(c => {
    const i = c.indexOf("="); return [c.slice(0, i), decodeURIComponent(c.slice(i + 1))]; }));
  let t = {};
  try { t = JSON.parse(ck["hm-user-login-info"]).token_info || {}; } catch (e) {}
  const id = t.user_id || ck.userid, token = t.app_token || ck.apptoken;
  if (location.hostname !== "watchface.zepp.com" || !id || !token)
    return console.log("ERRO: entre na conta em https://watchface.zepp.com e rode de novo.");
  const vistos = [], achadas = {};
  for (const s of ["api-mifit-us3", "api-mifit-us2", "api-mifit"]) {
    try {
      const r = await fetch(`https://${s}.zepp.com/users/${id}/devices?enableMultiDevice=true`, {
        headers: { apptoken: token, appname: "com.huami.midong", appplatform: "android_phone" } });
      if (!r.ok) { vistos.push(`${s}: HTTP ${r.status}`); continue; }
      for (const d of (await r.json()).items || []) {
        const chave = (JSON.parse(d.additionalInfo || "{}").auth_key || "").replace(/^0x/, "");
        const ok = /^[0-9a-fA-F]{32}$/.test(chave);
        vistos.push(`${d.macAddress} chave: ${ok ? "sim" : "nao"}`);
        if (ok && (!PULSEIRA || (d.macAddress || "").toUpperCase() === PULSEIRA.toUpperCase())) achadas[d.macAddress] = chave;
      }
    } catch (e) { vistos.push(`${s}: ${e.name}`); }
  }
  const macs = Object.keys(achadas);
  if (macs.length !== 1)
    return console.log(macs.length ? "Ha mais de uma: preencha PULSEIRA no codigo." : "Pulseira nao encontrada.",
      "Lista:", [...new Set(vistos)].join(" | "));
  const a = document.createElement("a");
  a.href = URL.createObjectURL(new Blob([achadas[macs[0]] + "\n"], { type: "text/plain" }));
  a.download = "miband5_chave.txt"; a.click();
  console.log("PRONTO: arquivo miband5_chave.txt baixado. Pulseira:", macs[0]);
})();
