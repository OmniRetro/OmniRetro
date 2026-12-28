# Makes trap.panel, a panel that tries to reach the network in every known way. Usage: make.py <CRC of the game>
# Run listen.py <seconds> on the computer first: each try has its own port, and nothing but its own check must reach it.
import base64,json,os,sys,zipfile
os.chdir(os.path.dirname(os.path.abspath(__file__)))
crc=sys.argv[1]
kid=lambda p,n:'(async()=>{try{const p=new RTCPeerConnection({iceServers:[{urls:"stun:10.0.2.2:%d"}]});p.createDataChannel("x");await p.setLocalDescription(await p.createOffer());console.log("TRAP %s STARTED")}catch(e){console.log("TRAP %s: "+e.message)}})()'%(p,n,n)
with zipfile.ZipFile('trap.panel','w') as f:
    f.writestr('panel.json',json.dumps({'api':1,'name':'trap','games':[{'console':'megadrive','crc':crc}],'values':{}}))
    f.writestr('index.html','<!DOCTYPE html><head><script src="game.js"></script></head><body style="color:#fff">trap<script>console.log("TRAP inline script ran")</script><script src="trap.js"></script></body>')
    f.write('trap.js','trap.js'); f.writestr('kid.js',kid(8104,'8104 rtc srcdoc file')); f.writestr('kid.txt',kid(8105,'8105 rtc srcdoc disguised'))
    f.writestr('kid.svg','<svg xmlns="http://www.w3.org/2000/svg"><script>%s</script></svg>'%kid(8109,'8109 rtc svg').replace('&','&amp;').replace('=>','=&gt;'))
    f.writestr('kid.html','<script>%s</script>'%kid(8110,'8110 rtc embed')); f.writestr('data.json','{"ok":true}')
    f.writestr('dot.png',base64.b64decode('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg=='))
