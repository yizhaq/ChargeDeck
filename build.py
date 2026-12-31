import os
os.makedirs('assets',exist_ok=True)
s=open('app.html',encoding='utf-8').read().replace('/*PROTO*/',open('proto.js',encoding='utf-8').read())
s=s.replace('/*LANG*/',open('lang.js',encoding='utf-8').read())
open('assets/index.html','w',encoding='utf-8').write(s)
