"""Join existing catalog data for the owner's 26 descriptions. No JAR export."""
import hashlib,json
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
def main():
 source=ROOT/'docs/encyclopedia_catalog.json';catalog=json.loads(source.read_text('utf-8'))
 missing=json.loads((ROOT/'docs/data/missing-descriptions.json').read_text('utf-8'))
 entries={e['registryId']:e for e in catalog['entries']};rows=[];recipes={};groups={}
 for m in missing:
  e=entries[m['registryId']];assert e['descriptionStatus']!='supplied';rows.append(dict(e,descriptionRu=None,descriptionEn=None,authoringStatus='awaiting_owner_text'))
  for rid in e['recipeIds']:
   r=catalog['recipes'][rid];recipes[rid]=r
   # Keep referenced groups by actual schema rather than assuming input strings.
   raw=json.dumps(r)
   for gid,group in catalog['ingredientGroups'].items():
    if json.dumps(gid) in raw:groups[gid]=group
 assert len(rows)==len({r['registryId'] for r in rows})==26
 packet={'schema':1,'catalogVersion':catalog['version'],'catalogSha256':hashlib.sha256(source.read_bytes()).hexdigest(),'scope':'26 existing missing descriptions, factual data only; alternatives are choices; requires_review is not an implemented process; temperature is device level, not degrees','count':len(rows),'entries':rows,'recipes':recipes,'ingredientGroups':groups}
 (ROOT/'docs/data/drink-authoring-packet.json').write_text(json.dumps(packet,ensure_ascii=False,indent=2)+'\n','utf-8')
 lines=['# Пакет для индивидуальных описаний 26 напитков','','Источник — существующий каталог 0.2.13.1. Новых игровых записей и текстов не добавлено. [Машиночитаемый пакет](data/drink-authoring-packet.json) содержит рецепты, альтернативы, жидкости, фактические свойства и статусы. Полный каталог не экспортировался повторно.','','Нужны RU и EN тексты по descriptionKey. Не утверждать реальные медицинские/алкогольные эффекты, выдержку и температуру в градусах, если их нет в данных. Requires_review не заполнять придуманным процессом. Два смешанных напитка сохраняют спорную географию и не допускаются в лут.','','| Registry ID | RU | EN | География | Статус рецептур |','|---|---|---|---|---|']
 for e in rows:
  states=sorted({str(recipes[rid].get('status','requires_review')) for rid in e['recipeIds']})
  lines.append('| '+ ' | '.join([e['registryId'],e['nameRu'],e['nameEn'],e['region'],', '.join(states)])+' |')
 lines+=['','Это завершение подготовки CAT-001, а не утверждение художественных текстов. До получения текстов игра сохраняет существующее нейтральное описание.']
 (ROOT/'docs/DRINK_DESCRIPTIONS.md').write_text('\n'.join(lines)+'\n','utf-8')
 print(json.dumps({'entries':len(rows),'recipes':len(recipes),'ingredientGroups':len(groups)}))
if __name__=='__main__':main()
