# Regla: cada cambio de arquitectura suma una Vista general y un Detalle nuevos; las anteriores no se modifican.
import base64, html, pathlib, sys
ICONS=pathlib.Path(__file__).parent/'iconos'
FILL={'front':('#d5e8d4','#82b366'),'api':('#dae8fc','#6c8ebf'),'app':('#fff2cc','#d6b656'),'port':('#ffffff','#666666'),'infra':('#e1d5e7','#9673a6'),'db':('#f5f5f5','#666666'),'ext':('#ffe6cc','#d79b00'),'group':('#fbfbfb','#999999')}
class Page:
    def __init__(s,name): s.name=name; s.c=[]; s.n=0; s.area=[10**6,0,0]; s.tiene_guia=False
    def _medir(s,x,y,w,h): s.area=[min(s.area[0],x),max(s.area[1],x+w),max(s.area[2],y+h)]
    def guia(s,*lineas):
        x0,x1,y1=s.area
        s.box(chr(10).join(('<b>Como leer este diagrama</b>',)+lineas),x0,y1+30,max(x1-x0,900),40+24*len(lineas),'ext'); s.tiene_guia=True
    def _id(s): s.n+=1; return f'n{s.n}'
    def box(s,text,x,y,w,h,kind,group=False,shape=''):
        s._medir(x,y,w,h); i=s._id(); f,k=FILL[kind]
        st=f'rounded=1;arcSize=6;whiteSpace=wrap;html=1;fillColor={f};strokeColor={k};fontSize=12;'
        if group: st+='verticalAlign=top;align=left;spacingLeft=14;spacingTop=4;fontStyle=1;fontSize=13;'
        if shape=='db': st=f'shape=cylinder3;whiteSpace=wrap;html=1;size=12;fillColor={f};strokeColor={k};fontSize=12;'
        s.c.append(f'<mxCell id="{i}" value="{html.escape(text.replace(chr(10),"<br>"))}" style="{st}" vertex="1" parent="1"><mxGeometry x="{x}" y="{y}" width="{w}" height="{h}" as="geometry"/></mxCell>')
        return i
    def icon(s,name,color,x,y,size=44):
        svg=(ICONS/f'{name}.svg').read_text(encoding='utf-8').replace('<svg ',f'<svg fill="{color}" ',1)
        data=base64.b64encode(svg.encode()).decode()
        s.c.append(f'<mxCell id="{s._id()}" value="" style="shape=image;imageAspect=0;aspect=fixed;image=data:image/svg+xml,{data};" vertex="1" parent="1"><mxGeometry x="{x}" y="{y}" width="{size}" height="{size}" as="geometry"/></mxCell>')
    def card(s,icon,color,title,sub,x,y,w,h,border=None):
        s._medir(x,y,w,h); i=s._id()
        s.c.append(f'<mxCell id="{i}" value="{html.escape("<b>"+title+"</b><br><font color=#555555>"+sub.replace(chr(10),"<br>")+"</font>")}" style="rounded=1;arcSize=10;shadow=1;whiteSpace=wrap;html=1;fillColor=#ffffff;strokeColor={border or color};strokeWidth=2;align=left;spacingLeft=70;fontSize=12;" vertex="1" parent="1"><mxGeometry x="{x}" y="{y}" width="{w}" height="{h}" as="geometry"/></mxCell>')
        s.icon(icon,color,x+14,y+(h-44)//2)
        return i
    def title(s,text): s.c.append(f'<mxCell id="{s._id()}" value="{html.escape(text)}" style="text;html=1;fontSize=20;fontStyle=1;" vertex="1" parent="1"><mxGeometry x="20" y="10" width="900" height="30" as="geometry"/></mxCell>')
    def link(s,a,b,label='',dashed=False,exit=None):
        st='endArrow=block;endFill=1;html=1;rounded=1;edgeStyle=orthogonalEdgeStyle;fontSize=11;labelBackgroundColor=#ffffff;'+('dashed=1;' if dashed else '')+(exit or '')
        s.c.append(f'<mxCell id="{s._id()}" value="{html.escape(label)}" style="{st}" edge="1" parent="1" source="{a}" target="{b}"><mxGeometry relative="1" as="geometry"/></mxCell>')
    def xml(s,i):
        if not s.tiene_guia: raise SystemExit(f'Falta la nota guia() en la pagina {s.name}')
        return f'<diagram id="p{i}" name="{html.escape(s.name)}"><mxGraphModel grid="1" gridSize="10" page="0"><root><mxCell id="0"/><mxCell id="1" parent="0"/>{"".join(s.c)}</root></mxGraphModel></diagram>'

down='exitX=0.5;exitY=1;entryX=0.5;entryY=0;'

# Regla: cada etapa suma una Vista general y un Detalle nuevos; las anteriores no se modifican. La nota guia() es obligatoria.
# Etapa 1 de la unidad 4: catalog-service + borde nginx
v5=Page('Vista general 5 - microservicios E1'); v5.title('eShop - arquitectura general (unidad 4, etapa 1: catalog-service + borde nginx, solo local)')
nav=v5.card('googlechrome','#4285F4','Navegador','usuario final',40,230,230,80)
v5.box('Docker Compose local (proyecto eshop-micro) - Render no cambia',310,80,1290,600,'group',True)
edge=v5.card('nginx','#009639','Borde nginx :8090','= /api/v1/products -> CATALOG_UPSTREAM\n/api/ -> monolito  ·  / -> SPA\nheader X-Upstream',340,215,330,110)
spa=v5.card('angular','#DD0031','SPA (build del lab 1)','la sirve el borde; en Render es\nun Static Site aparte',340,470,330,90)
cat=v5.card('springboot','#6DB33F','catalog-service (NUEVO)','GET /api/v1/products\nvalida el JWT, no emite\nhexagonal · archetype 2.7.2',790,130,360,110,border='#2e7d32')
mon=v5.card('springboot','#6DB33F','eshop-monolith (imagen u1-final)','identity · catalog · basket · ordering\nemite el JWT (HS256)',790,380,360,110)
dbc=v5.box('<b>PostgreSQL: base catalog</b>\nrol catalog_svc\nschema catalog (9 productos)',1260,130,280,110,'db',shape='db')
dbe=v5.box('<b>PostgreSQL: base eshop</b>\nrol eshop\nschemas identity | catalog | basket | ordering',1260,380,300,110,'db',shape='db')
v5.link(nav,edge,'HTTP',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); v5.link(edge,cat,'GET /api/v1/products',exit='exitX=1;exitY=0.3;entryX=0;entryY=0.5;')
v5.link(edge,mon,'resto de /api/*',exit='exitX=1;exitY=0.8;entryX=0;entryY=0.5;'); v5.link(edge,spa,'/',exit=down)
v5.link(cat,dbc,'JDBC',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); v5.link(mon,dbe,'JDBC',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); v5.link(mon,cat,'mismo secreto: valida el token',True,exit='exitX=0.5;exitY=0;entryX=0.5;entryY=1;')
k=v5.card('k6','#7D64FF','k6 (profile load)','simula 20 usuarios contra el borde',40,520,230,80)
v5.link(k,edge,'',True,exit='exitX=0.5;exitY=0;entryX=0;entryY=1;')
v5.guia('Strangler: una capacidad (el listado del catalogo) se saca del monolito por vez; el borde decide a quien llamar y se puede volver atras.',
        'Borde nginx: unica entrada. Con CATALOG_UPSTREAM=monolith el listado vuelve al monolito sin tocar codigo. k6 simula usuarios (no existe en produccion).',
        'Cada servicio tiene su propia base y su propio usuario de base; catalog_svc no puede entrar a la base del monolito. Probado solo en local (compose).',
        'Flecha llena: llamada. Flecha punteada: dependencia de seguridad (el servicio nuevo valida los tokens que emite el monolito).')

d5=Page('Detalle E1'); d5.title('catalog-service (etapa 1 de la unidad 4): capas, seguridad y datos')
cl=d5.box('Cliente\nAuthorization: Bearer',40,60,300,70,'front')
e=d5.box('<b>Borde nginx</b>\nlocation = /api/v1/products\nresolver de Docker (arranca aunque el servicio este caido)\ntraceparent y X-Request-Id pasan al servicio',40,200,300,150,'infra')
d5.box('catalog-service (proyecto independiente, hexagonal)',420,60,820,660,'group',True)
ctl=d5.box('api.rest\nProductController (GET /api/v1/products)\nApiExceptionHandler (RFC 9457) · Cache-Control private 60 s',450,110,380,80,'api')
sec=d5.box('infrastructure.config\nSecurityConfig: resource server HS256\nJwtResourceProperties (secreto, emisor)',860,110,360,80,'infra')
uc=d5.box('application.usecase\nCatalogUseCaseImpl  @Cacheable(products)',460,260,360,60,'app')
po=d5.box('domain.port.in: ListProductsUseCase\ndomain.port.out: ProductRepository\ndomain.model: Product (record, validado)',440,380,400,70,'port')
ad=d5.box('infrastructure.persistence\nJpaProductRepositoryAdapter',450,520,320,60,'infra')
ca=d5.box('infrastructure.config\nCacheConfig: si la cache falla, se lee la base',860,520,360,60,'infra')
fl=d5.box('Flyway V1 (tabla) · V2 (seed ids 1-9)\nhealth: liveness sin dependencias, readiness con base',860,620,360,60,'port')
db=d5.box('<b>PostgreSQL base catalog</b>\nrol catalog_svc (sin permiso sobre eshop)\nschema catalog',440,780,340,110,'db',shape='db')
d5.link(cl,e,'',exit=down); d5.link(e,ctl,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); d5.link(sec,ctl,'protege',True,exit='exitX=0;exitY=0.5;entryX=1;entryY=0.5;')
d5.link(ctl,uc,'port.in',exit=down); d5.link(uc,po,exit=down); d5.link(ad,po,'implementa',True,exit='exitX=0.5;exitY=0;entryX=0.3;entryY=1;'); d5.link(ca,uc,'cache',True,exit='exitX=0.5;exitY=0;entryX=1;entryY=0.5;'); d5.link(ad,db,'JDBC',exit=down)
d5.guia('Capas (hexagonal): api recibe HTTP; application coordina el caso de uso; los puertos son interfaces; infrastructure habla con la base y la seguridad.',
        'Resource server: este servicio solo valida el token (firma, vencimiento, emisor); no tiene login. El token lo emite el monolito con el mismo secreto.',
        'Flyway crea la tabla y los 9 productos (los mismos ids que el monolito, copia temporal hasta la etapa 2). @Cacheable guarda cada pagina en memoria sin vencimiento (el catalogo solo cambia al desplegar una migracion); el vencimiento se define cuando haya Redis.',
        'Flecha llena: llama. Flecha punteada: implementa una interfaz o protege. Probado solo en local.')

# Etapa 2 de la unidad 4: el carrito del monolito consulta a catalog-service por HTTP
v6=Page('Vista general 6 - microservicios E2'); v6.title('eShop - arquitectura general (unidad 4, etapa 2: basket llama a catalog por red, solo local)')
nav6=v6.card('googlechrome','#4285F4','Navegador','usuario final',40,230,230,80)
v6.box('Docker Compose local (proyecto eshop-micro) - Render no cambia',310,80,1290,640,'group',True)
edge6=v6.card('nginx','#009639','Borde nginx :8090','/api/v1/products -> catalog-service\n/api/ -> monolito  ·  / -> SPA',340,215,330,110)
cat6=v6.card('springboot','#6DB33F','catalog-service','GET /api/v1/products y /{id}\nvalida el JWT, cache por id',790,130,360,110)
mon6=v6.card('springboot','#6DB33F','eshop-monolith (copia E2, sin catalogo)','identity · basket · ordering\nbasket consulta a catalog por HTTP',790,400,360,110,border='#2e7d32')
dbc6=v6.box('<b>PostgreSQL: base catalog</b>\nrol catalog_svc',1260,130,280,100,'db',shape='db')
dbe6=v6.box('<b>PostgreSQL: base eshop</b>\nschemas identity | basket | ordering\n(el schema catalog ya no existe)',1260,400,300,110,'db',shape='db')
tempo=v6.box('<b>Grafana LGTM (profile obs)</b>\nTempo: una traza con spans de los dos servicios',790,590,360,90,'ext')
v6.link(nav6,edge6,'HTTP',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); v6.link(edge6,cat6,'listado',exit='exitX=1;exitY=0.3;entryX=0;entryY=0.5;'); v6.link(edge6,mon6,'carrito, login, pedidos',exit='exitX=1;exitY=0.8;entryX=0;entryY=0.5;')
v6.link(mon6,cat6,'NUEVO: GET /api/v1/products/{id}\ntoken del usuario + traceparent',exit='exitX=0.5;exitY=0;entryX=0.5;entryY=1;')
v6.link(cat6,dbc6,'JDBC',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); v6.link(mon6,dbe6,'JDBC',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;')
v6.link(mon6,tempo,'trazas OTLP',True,exit='exitX=0.5;exitY=1;entryX=0.5;entryY=0;')
v6.guia('Etapa 2: el catalogo dejo de estar duplicado. El carrito (en el monolito) le pregunta a catalog-service el nombre y precio cada vez que se agrega un producto.',
        'Es la primera llamada de red entre servicios: puede ser lenta o fallar. Por eso lleva timeouts, reintento (solo en lecturas) y un circuit breaker; si el catalogo cae, agregar responde 503 y el resto sigue.',
        'El token del usuario viaja en la llamada y catalog-service lo valida; el traceparent hace que una sola traza muestre los dos servicios.',
        'Flecha llena: llamada. Probado solo en local (compose); Render sigue con el monolito del lab 1.')

d6=Page('Detalle E2'); d6.title('Carrito -> catalogo (etapa 2 de la unidad 4): puerto, adaptador y resiliencia')
c6=d6.box('PUT /api/v1/cart/items/{id}\nIf-Match + Bearer token',40,60,300,70,'front')
d6.box('Monolito: modulo basket (hexagonal)',420,40,900,610,'group',True)
ct=d6.box('api.rest\nCartController\nBasketExceptionHandler: 404 PRODUCT_NOT_FOUND\n503 CATALOG_UNAVAILABLE + Retry-After',450,90,400,90,'api')
us=d6.box('application.usecase\nCartUseCaseImpl.setQuantity',450,230,400,60,'app')
pt6=d6.box('domain.port.out: ProductCatalog\ndomain.model: CatalogProduct (id, nombre, precio)\nexcepciones: ProductNotFound / CatalogUnavailable',450,350,400,90,'port')
cb=d6.box('<b>Circuit breaker</b>\ncerrado -> (50 % de fallas en 5+ llamadas) -> abierto 10 s\n-> semiabierto (2 pruebas) -> cerrado\nAbierto: responde ya, sin llamar',450,500,400,100,'ext')
ad6=d6.box('infrastructure.catalog\nCatalogHttpAdapter\n@Retry (2 intentos, solo GET) + @CircuitBreaker',900,350,380,90,'infra')
api6=d6.box('CatalogApi (@HttpExchange)\nRestClient de la plataforma:\ntimeouts 1 s / 2 s · traceparent · token reenviado',900,500,380,100,'infra')
cs6=d6.box('<b>catalog-service</b>\nGET /api/v1/products/{id}\n200 · 404 · 401',920,720,340,90,'api')
d6.link(c6,ct,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.3;'); d6.link(ct,us,'port.in',exit=down); d6.link(us,pt6,'find(id)',exit=down)
d6.link(ad6,pt6,'implementa',True,exit='exitX=0;exitY=0.5;entryX=1;entryY=0.5;'); d6.link(ad6,api6,'',exit=down); d6.link(ad6,cb,'cuenta fallas',True,exit='exitX=0;exitY=0.9;entryX=1;entryY=0.2;'); d6.link(api6,cs6,'HTTP',exit=down)
d6.guia('El caso de uso depende de un puerto del dominio (ProductCatalog), no de HTTP: el adaptador de infrastructure es el unico que sabe que el catalogo esta en otro servicio.',
        'El adaptador traduce: 404 del catalogo = ProductNotFound (error de negocio, no se reintenta ni cuenta para el circuito); timeout o 5xx = CatalogUnavailable (se reintenta una vez y cuenta).',
        'Circuit breaker: tras fallas seguidas se abre y las siguientes llamadas fallan al instante en vez de esperar; despues de 10 s deja pasar 2 de prueba. Reintentar solo es seguro porque es una lectura (GET).',
        'Flecha llena: llama. Flecha punteada: implementa o mide. Probado solo en local.')

out=pathlib.Path(sys.argv[1])
out.write_text('<mxfile>'+''.join(p.xml(i) for i,p in enumerate([v5,d5,v6,d6]))+'</mxfile>',encoding='utf-8')
