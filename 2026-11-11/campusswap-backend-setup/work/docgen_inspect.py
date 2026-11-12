import json, os
p = r"d:\JAVA\JAVA-code\CampusSwap\2026-11-11\campusswap-backend-setup\outputs\openapi.json"
d = json.load(open(p, encoding="utf-8"))
print("tags:", [t["name"] for t in d["tags"]])
for path, item in d["paths"].items():
    for m, o in item.items():
        if m not in ("get","post","put","patch","delete"): continue
        sec = "public" if o.get("security") == [] else "auth"
        print(f'{m.upper():6} {path:52} tag={o["tags"][0]:6} {sec:6} params={len(o.get("parameters",[]))} op={o["operationId"]}')
print("---sample success---")
print(json.dumps(d["paths"]["/commodities"]["get"]["responses"]["200"], ensure_ascii=False)[:600])
print("---sample body---")
print(json.dumps(d["paths"]["/orders"]["post"]["requestBody"], ensure_ascii=False))
print("---sample error---")
print(json.dumps(d["paths"]["/orders"]["post"]["responses"]["409"], ensure_ascii=False))
print("---multipart---")
print(json.dumps(d["paths"]["/files/images"]["post"]["requestBody"], ensure_ascii=False)[:500])
