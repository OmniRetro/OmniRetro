import selectors,socket,sys,time
s=selectors.DefaultSelector(); hits={}
for p in range(8100,8132):
    t=socket.socket(); t.setsockopt(socket.SOL_SOCKET,socket.SO_REUSEADDR,1); t.bind(('127.0.0.1',p)); t.listen(); t.setblocking(False); s.register(t,1,(p,'tcp'))
    u=socket.socket(socket.AF_INET,socket.SOCK_DGRAM); u.bind(('127.0.0.1',p)); u.setblocking(False); s.register(u,1,(p,'udp'))
end=time.time()+float(sys.argv[1])
while time.time()<end:
    for k,_ in s.select(.5):
        hits[k.data]=hits.get(k.data,0)+1
        if k.data[1]=='tcp': k.fileobj.accept()[0].close()
        else: k.fileobj.recv(4000)
print('REACHED THE NETWORK:',sorted(hits) or 'nothing')
