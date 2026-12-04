import asyncio,json,sys
from pathlib import Path
totals={'connections':0,'bytes':0,'oneWayDelayMs':100}
async def connection(reader,writer):
 totals['connections']+=1
 try:
  r,w=await asyncio.open_connection('127.0.0.1',25589)
  async def pump(src,dst):
   try:
    while data:=await src.read(65536):
     await asyncio.sleep(.1 if (Path(sys.argv[1]).parents[2]/'work/autonomous-20261204/server-ready.json').exists() else 0);totals['bytes']+=len(data);dst.write(data);await dst.drain()
   finally:dst.close()
  await asyncio.gather(pump(reader,w),pump(r,writer))
 except (ConnectionError,OSError):writer.close()
 finally:Path(sys.argv[1]).write_text(json.dumps(totals))
async def main():
 server=await asyncio.start_server(connection,'127.0.0.1',25590)
 async with server:await server.serve_forever()
asyncio.run(main())

