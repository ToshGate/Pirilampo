"""Seeds a Firefly III instance with realistic Portuguese household data for screenshots."""
import json, sys, urllib.request, datetime as dt
URL, TOKEN = sys.argv[1], sys.argv[2]
def call(method, path, body=None):
    req = urllib.request.Request(URL + "/api/v1/" + path, method=method, data=json.dumps(body).encode() if body else None,
        headers={"Authorization": "Bearer " + TOKEN, "Accept": "application/json", "Content-Type": "application/json"})
    try:
        with urllib.request.urlopen(req) as r: return json.loads(r.read() or b"{}")
    except urllib.error.HTTPError as e:
        print(method, path, e.code, e.read()[:300]); raise
today = dt.date.today(); m0 = today.replace(day=1); prev = (m0 - dt.timedelta(days=1)).replace(day=1)
def acc(name, role, opening, **kw):
    b = {"name": name, "type": "asset", "account_role": role, "opening_balance": opening, "opening_balance_date": str(prev), "include_net_worth": True}
    b.update(kw); return call("POST", "accounts", b)["data"]["id"]
own = acc("Activobank", "defaultAsset", "1850.00")
joint = acc("Conta conjunta", "sharedAsset", "640.00")
card = acc("Cartão Visa", "ccAsset", "-180.00", credit_card_type="monthlyFull", monthly_payment_date=str(m0.replace(day=5)))
save = acc("Poupança", "savingAsset", "4200.00")
for c in ["Supermercado", "Casa", "Restaurantes", "Transportes", "Subscrições", "Saúde", "Lazer"]:
    call("POST", "categories", {"name": c})
for t in ["ginásio", "férias", "natal"]:
    call("POST", "tags", {"tag": t})
budgets = {}
for name, amount in [("Supermercado", "450"), ("Lazer", "120"), ("Restaurantes", "150")]:
    bid = call("POST", "budgets", {"name": name, "active": True})["data"]["id"]; budgets[name] = bid
    call("POST", f"budgets/{bid}/limits", {"budget_id": bid, "amount": amount, "start": str(m0), "end": str((m0 + dt.timedelta(days=32)).replace(day=1) - dt.timedelta(days=1))})
bills = {}
for name, amount, day in [("Hevy", "3.49", 1), ("Netflix", "13.99", 12), ("Internet NOS", "39.90", 20), ("Renda", "750.00", 8)]:
    bills[name] = call("POST", "bills", {"name": name, "amount_min": amount, "amount_max": amount, "date": str(prev.replace(day=day)), "repeat_freq": "monthly", "skip": 0, "active": True})["data"]["id"]
def tx(kind, date, amount, desc, src=None, dst=None, src_name=None, dst_name=None, cat=None, tags=None, budget=None, bill=None):
    s = {"type": kind, "date": f"{date}T{10 + len(desc) % 9:02d}:15:00+00:00", "amount": amount, "description": desc}
    if src: s["source_id"] = src
    if src_name: s["source_name"] = src_name
    if dst: s["destination_id"] = dst
    if dst_name: s["destination_name"] = dst_name
    if cat: s["category_name"] = cat
    if tags: s["tags"] = tags
    if budget: s["budget_id"] = budgets[budget]
    if bill: s["bill_id"] = bills[bill]
    call("POST", "transactions", {"error_if_duplicate_hash": False, "apply_rules": True, "transactions": [s]})
for base in [prev, m0]:
    d = lambda n: base.replace(day=n)
    if base == m0 and today.day < 2: continue
    tx("deposit", (base - dt.timedelta(days=3)) if base == m0 else d(1), "1620.00", "Ordenado", src_name="Empresa Lda", dst=own, cat=None)
    tx("deposit", d(1), "500.00", "Contribuição Família", src_name="Família", dst=joint)
    tx("transfer", d(1), "500.00", "Para a conta conjunta", src=own, dst=joint)
    tx("withdrawal", d(1), "3.49", "Subscrição Hevy", src=own, dst_name="Hevy", cat="Subscrições", tags=["ginásio"], bill="Hevy")
    tx("transfer", d(5), "180.00", "Pagamento do cartão", src=own, dst=card)
    items = [
        (2, "67.45", "Compras da semana", joint, "Continente", "Supermercado", "Supermercado"),
        (3, "12.80", "Almoço", card, "Tasca da Esquina", "Restaurantes", "Restaurantes"),
        (4, "45.00", "Gasóleo", own, "Galp", "Transportes", None),
        (6, "23.10", "Pão e fruta", joint, "Pingo Doce", "Supermercado", "Supermercado"),
        (7, "18.50", "Farmácia", own, "Farmácia Central", "Saúde", None),
        (8, "750.00", "Renda", joint, "Senhorio", "Casa", None),
        (8, "34.90", "Cinema e jantar", card, "NOS Cinemas", "Lazer", "Lazer"),
        (9, "82.30", "Compras do mês", joint, "Continente", "Supermercado", "Supermercado"),
    ]
    for day, amount, desc, src, dst, cat, budget in items:
        if base == m0 and day > today.day: continue
        tx("withdrawal", d(day), amount, desc, src=src, dst_name=dst, cat=cat, budget=budget, bill="Renda" if desc == "Renda" else None)
    if base == prev:
        for day, amount, desc, dst, cat in [(12, "13.99", "Netflix", "Netflix", "Subscrições"), (15, "54.20", "Compras", "Lidl", "Supermercado"), (20, "39.90", "Internet", "NOS", "Casa"), (22, "61.00", "Jantar de grupo", "Restaurante Mar", "Restaurantes"), (27, "120.00", "Prendas", "Fnac", "Lazer")]:
            tx("withdrawal", d(day), amount, desc, src=own, dst_name=dst, cat=cat, tags=["natal"] if desc == "Prendas" else None, bill={"Netflix": "Netflix", "Internet": "Internet NOS"}.get(desc))
tx("transfer", m0.replace(day=2), "200.00", "Poupar", src=own, dst=save)
p = call("POST", "piggy-banks", {"name": "Férias de verão", "target_amount": "1500", "start_date": str(prev), "transaction_currency_code": "EUR",
    "accounts": [{"account_id": save, "current_amount": "620"}]})
call("POST", "piggy-banks", {"name": "Fundo de emergência", "target_amount": "3000", "start_date": str(prev), "transaction_currency_code": "EUR",
    "accounts": [{"account_id": save, "current_amount": "2100"}]})
print("seeded")
