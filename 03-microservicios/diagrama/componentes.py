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

v7=Page('Vista general 7 - microservicios E3'); v7.title('eShop - arquitectura general (unidad 4, etapa 3: el carrito es basket-service y el checkout lo lee por red, solo local)')
nav7=v7.card('googlechrome','#4285F4','Navegador','usuario final',40,330,230,80)
v7.box('Docker Compose local (proyecto eshop-micro) - Render no cambia',310,60,1430,760,'group',True)
edge7=v7.card('nginx','#009639','Borde nginx :8090','/api/v1/products -> catalog-service\n/api/v1/cart -> basket-service\n/api/ -> monolito  ·  / -> SPA',340,310,340,120)
cat7=v7.card('springboot','#6DB33F','catalog-service','GET /api/v1/products y /{id}',900,100,340,100)
bas7=v7.card('springboot','#6DB33F','basket-service (NUEVO)','carrito con version y ETag\nDELETE /api/v1/cart con If-Match',900,330,340,110,border='#2e7d32')
mon7=v7.card('springboot','#6DB33F','eshop-monolith (copia E3)','identity · ordering\ncheckout lee y vacia el carrito',900,600,340,110,border='#2e7d32')
dbc7=v7.box('<b>base catalog</b>\nrol catalog_svc',1400,100,280,90,'db',shape='db')
dbb7=v7.box('<b>base basket</b>\nrol basket_svc',1400,335,280,90,'db',shape='db')
dbe7=v7.box('<b>base eshop</b>\nschemas identity | ordering\n(basket ya no existe aqui)',1400,605,300,100,'db',shape='db')
v7.link(nav7,edge7,'HTTP',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); v7.link(edge7,cat7,'listado',exit='exitX=1;exitY=0.2;entryX=0;entryY=0.5;'); v7.link(edge7,bas7,'carrito',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); v7.link(edge7,mon7,'login, pedidos',exit='exitX=1;exitY=0.9;entryX=0;entryY=0.5;')
v7.link(bas7,cat7,'GET /products/{id}',exit='exitX=0.5;exitY=0;entryX=0.5;entryY=1;')
v7.link(mon7,bas7,'NUEVO checkout: GET cart y\nDELETE cart (If-Match)',exit='exitX=0.5;exitY=0;entryX=0.5;entryY=1;')
v7.link(cat7,dbc7,'JDBC',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); v7.link(bas7,dbb7,'JDBC',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); v7.link(mon7,dbe7,'JDBC',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;')
v7.guia('Etapa 3: el carrito salio del monolito y tiene su propia base. Cada servicio solo entra a su base (rol propio), asi que ya no hay una transaccion que cubra pedido y carrito a la vez.',
        'El monolito (ahora solo usuarios y pedidos) lee el carrito por HTTP al confirmar la compra y lo vacia despues. Si basket-service cae, comprar responde 503 sin crear nada; el resto sigue.',
        'Los tres servicios validan el mismo JWT por su cuenta y el token del usuario se reenvia en cada llamada interna.',
        'Flecha llena: llamada. Probado solo en local (compose); Render sigue con el monolito del lab 1.')

d7=Page('Detalle E3'); d7.title('Checkout repartido (etapa 3 de la unidad 4): el orden de los pasos evita perder el carrito y duplicar pedidos')
s0=d7.box('POST /api/v1/orders\nIdempotency-Key + Bearer token',40,60,300,70,'front')
d7.box('Monolito: modulo ordering (hexagonal)',420,40,640,720,'group',True)
p0=d7.box('<b>0. Reintento?</b>\nbusca un pedido con esa clave\nsi existe: lo devuelve (200) y reintenta vaciar\nsolo si el carrito es identico al pedido',450,90,580,90,'app')
p1=d7.box('<b>1. Lee el carrito</b> (CartClient, GET con version)\nbasket caido: 503 BASKET_UNAVAILABLE\nsin clave tomada y sin pedido creado',450,230,580,90,'infra')
p2=d7.box('<b>2. Una transaccion local</b>\ntoma la clave + guarda el pedido + completa la clave\ntodo o nada',450,380,580,90,'app')
p3=d7.box('<b>3. Vacia el carrito</b> (DELETE con If-Match = version leida)\nsi falla: el pedido ya existe, se avisa y se responde 201;\nreintentar con la misma clave lo vuelve a intentar',450,530,580,100,'infra')
bk=d7.box('<b>basket-service</b>\nGET /api/v1/cart (200 + ETag)\nDELETE /api/v1/cart: 204 · 412 si cambio · 428',1180,230,340,110,'api')
bk2=d7.box('<b>Ventana de inconsistencia</b>\nentre 2 y 3 el pedido existe y el carrito\ntodavia tiene los items; se cierra con la\nmisma clave. Un broker (unidad 11) la cerraria sola',1180,500,340,120,'ext')
d7.link(s0,p0,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.3;'); d7.link(p0,p1,'no existe',exit=down); d7.link(p1,p2,'carrito leido',exit=down); d7.link(p2,p3,'pedido creado',exit=down)
d7.link(p1,bk,'GET',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); d7.link(p3,bk,'DELETE',exit='exitX=1;exitY=0.3;entryX=0;entryY=0.8;'); d7.link(p3,bk2,'',True,exit='exitX=1;exitY=0.8;entryX=0;entryY=0.5;')
d7.guia('Primero se lee (sin efectos), despues se crea el pedido en una sola transaccion local y recien al final se vacia el carrito. Si se hiciera al reves, un fallo dejaria al usuario sin carrito y sin pedido.',
        'La Idempotency-Key hace seguro reintentar: la misma clave devuelve el mismo pedido y nunca crea otro; vaciar usa If-Match, asi que no borra un carrito que el usuario ya modifico.',
        'El GET se reintenta solo (es una lectura); el DELETE no, porque lo reintenta el cliente con la misma clave.',
        'Flecha llena: llama. Flecha punteada: describe un riesgo. Probado solo en local.')

v8=Page('Vista general 8 - microservicios E4'); v8.title('eShop - arquitectura general (unidad 4, etapa 4: los pedidos son ordering-service y el monolito queda solo con identidad, solo local)')
nav8=v8.card('googlechrome','#4285F4','Navegador','usuario final',40,380,230,80)
v8.box('Docker Compose local (proyecto eshop-micro) - Render no cambia',310,40,1430,860,'group',True)
edge8=v8.card('nginx','#009639','Borde nginx :8090','/api/v1/products -> catalog\n/api/v1/cart -> basket\n/api/v1/orders -> ordering\n/api/ -> monolito  ·  / -> SPA',340,350,340,140)
cat8=v8.card('springboot','#6DB33F','catalog-service','GET /api/v1/products',900,70,340,90)
bas8=v8.card('springboot','#6DB33F','basket-service','carrito con version y ETag',900,250,340,90)
ord8=v8.card('springboot','#6DB33F','ordering-service (NUEVO)','checkout idempotente, pedidos\ngenerado con el archetype jwt-resource',900,450,340,110,border='#2e7d32')
mon8=v8.card('springboot','#6DB33F','eshop-monolith (solo identity)','usuarios, login, refresh\nemite el access token',900,690,340,100)
d1=v8.box('<b>base catalog</b>',1400,75,260,80,'db',shape='db'); d2=v8.box('<b>base basket</b>',1400,255,260,80,'db',shape='db'); d3=v8.box('<b>base ordering</b>\n+ idempotency_keys',1400,460,260,90,'db',shape='db'); d4=v8.box('<b>base eshop</b>\nschema identity',1400,695,260,90,'db',shape='db')
v8.link(nav8,edge8,'HTTP',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); v8.link(edge8,cat8,'',exit='exitX=1;exitY=0.1;entryX=0;entryY=0.5;'); v8.link(edge8,bas8,'',exit='exitX=1;exitY=0.35;entryX=0;entryY=0.5;'); v8.link(edge8,ord8,'pedidos',exit='exitX=1;exitY=0.65;entryX=0;entryY=0.5;'); v8.link(edge8,mon8,'login',exit='exitX=1;exitY=0.95;entryX=0;entryY=0.5;')
v8.link(bas8,cat8,'GET /products/{id}',exit='exitX=0.5;exitY=0;entryX=0.5;entryY=1;'); v8.link(ord8,bas8,'checkout: GET y DELETE cart',exit='exitX=0.5;exitY=0;entryX=0.5;entryY=1;')
for a,b in ((cat8,d1),(bas8,d2),(ord8,d3),(mon8,d4)): v8.link(a,b,'JDBC',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;')
v8.guia('Etapa 4: los pedidos salieron del monolito. Cada servicio tiene su base y su rol; el monolito conserva solo la identidad (usuarios y login).',
        'ordering-service sabe quien es el usuario por el token (lo valida solo) y le pide el carrito a basket-service al confirmar la compra; no necesita llamar a identity.',
        'El borde reparte cada ruta al servicio dueño. Si un servicio cae, solo falla lo suyo (y lo que dependa de el, con 503 claro).',
        'Flecha llena: llamada. Probado solo en local (compose); Render sigue con el monolito del lab 1.')

d8=Page('Detalle E4'); d8.title('Como nace un servicio nuevo (etapa 4 de la unidad 4): archetype + codigo movido')
a1=d8.box('<b>archetype 2.9.0</b>\ncapacidades: core, errors, observability,\nopenapi, persistence, httpclient, resilience,\n<b>jwt-resource</b> (includeSample=false)',40,60,360,120,'infra')
a2=d8.box('<b>Lo que ya trae</b>\nvalidacion del token (401 sin token)\nPostgreSQL + Flyway + Testcontainers\nArchUnit, Taikai, NullAway, JaCoCo',40,260,360,110,'app')
a3=d8.box('<b>Lo que se agrega</b>\nel dominio de ordering movido tal cual\nV1 de Flyway propio (schema ordering)\nadaptador HTTP a basket-service',40,450,360,110,'api')
d8.box('ordering-service resultante (hexagonal)',520,40,780,560,'group',True)
b1=d8.box('api.rest\nOrderController (checkout, listado, detalle)\nOrderingExceptionHandler: 503 BASKET_UNAVAILABLE',560,90,340,90,'api')
b2=d8.box('application.usecase\nCheckoutUseCaseImpl (clave idempotente)',560,240,340,70,'app')
b3=d8.box('domain\nOrder, CartSnapshot, puertos CartClient,\nOrderRepository, IdempotencyGuard',560,380,340,90,'port')
b4=d8.box('infrastructure\nbasket (HTTP + circuit breaker), persistence (JPA),\nconfig (JwtResourceSecurityConfig)',940,380,340,90,'infra')
e8=d8.box('<b>basket-service</b>\nGET/DELETE /api/v1/cart',940,500,340,70,'ext')
d8.link(a1,a2,'genera',exit=down); d8.link(a2,a3,'se completa con',exit=down)
d8.link(b1,b2,'port.in',exit=down); d8.link(b2,b3,'usa puertos',exit=down); d8.link(b4,b3,'implementa',True,exit='exitX=0;exitY=0.5;entryX=1;entryY=0.5;'); d8.link(b4,e8,'HTTP',exit=down)
d8.guia('Un servicio nuevo se genera con el archetype y trae la seguridad (solo valida tokens), la base y las pruebas de arquitectura; despues solo se agrega lo propio del negocio.',
        'El dominio de ordering se movio sin reescribirse: solo cambio el paquete. La unica pieza nueva es el adaptador que habla con basket-service.',
        'Si algo se repite en tres servicios (como la fabrica de errores), se lleva al ecosistema en vez de copiarlo otra vez.',
        'Flecha llena: llama. Flecha punteada: implementa. Probado solo en local.')

v9=Page('Vista general 9 - microservicios E5'); v9.title('eShop - arquitectura general (unidad 4, etapa 5: solo identity firma los tokens y los demas servicios los verifican con su clave publica, solo local)')
nav9=v9.card('googlechrome','#4285F4','Navegador','usuario final',40,380,230,80)
v9.box('Docker Compose local (proyecto eshop-micro) - Render no cambia',310,40,1430,860,'group',True)
edge9=v9.card('nginx','#009639','Borde nginx :8090','sin cambios de rutas',340,350,340,140)
cat9=v9.card('springboot','#6DB33F','catalog-service','valida con JWKS (starter security 2.11.0)',900,70,340,90)
bas9=v9.card('springboot','#6DB33F','basket-service','valida con JWKS (starter security 2.11.0)',900,250,340,90)
ord9=v9.card('springboot','#6DB33F','ordering-service','valida con JWKS (starter security 2.11.0)',900,450,340,90)
mon9=v9.card('springboot','#6DB33F','identity (eshop-monolith)','firma RS256 con la clave privada\npublica /.well-known/jwks.json',900,690,340,110,border='#2e7d32')
key9=v9.box('<b>Clave privada</b>\nvariable SIGNING_KEY (PEM)\nobligatoria en production\n<b>clave anterior</b>: solo la publica,\npara rotar sin cortar sesiones',1400,690,300,130,'ext')
v9.link(nav9,edge9,'HTTP',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); v9.link(edge9,mon9,'login',exit='exitX=1;exitY=0.95;entryX=0;entryY=0.5;')
v9.link(edge9,cat9,'',exit='exitX=1;exitY=0.1;entryX=0;entryY=0.5;'); v9.link(edge9,bas9,'',exit='exitX=1;exitY=0.35;entryX=0;entryY=0.5;'); v9.link(edge9,ord9,'',exit='exitX=1;exitY=0.65;entryX=0;entryY=0.5;')
v9.link(ord9,mon9,'los tres servicios leen el JWKS\n(cache, 2 s de timeout)',True,exit='exitX=0.5;exitY=1;entryX=0.5;entryY=0;')
v9.link(key9,mon9,'firma',exit='exitX=0;exitY=0.5;entryX=1;entryY=0.5;')
v9.guia('Etapa 5: antes los cuatro procesos compartian un secreto, asi que cualquiera podia emitir tokens. Ahora solo identity tiene la clave privada (RS256) y publica la publica en un JWKS.',
        'Los servicios piden ese JWKS, lo guardan en cache y rechazan tokens con otra clave, otro tipo (at+jwt), otro emisor, otra audiencia o vencidos. Ya no guardan ningun secreto.',
        'Al rotar la clave, un kid desconocido hace que el servicio vuelva a pedir el JWKS: no hace falta reiniciarlos.',
        'Flecha llena: llamada. Flecha punteada: lectura del JWKS. Probado solo en local (compose); Render sigue con el monolito del lab 1.')

d9=Page('Detalle E5'); d9.title('Como se valida un token (etapa 5 de la unidad 4): firma, tipo, emisor, audiencia y vencimiento')
t0=d9.box('<b>Authorization: Bearer ...</b>\nencabezado: alg RS256, typ at+jwt, kid',40,60,320,90,'front')
d9.box('Servicio (modo resource del starter security)',440,40,700,640,'group',True)
q1=d9.box('<b>1. Clave por kid</b>\nbusca el kid en el JWKS en cache;\nsi no esta, lo vuelve a pedir una vez',470,90,640,80,'infra')
q2=d9.box('<b>2. Firma y tipo</b>\nsolo RS256 con esa clave y typ at+jwt\n(un HS256 con el secreto viejo se rechaza)',470,220,640,80,'app')
q3=d9.box('<b>3. Reclamos</b>\nemisor (iss), audiencia eshop-api (aud), vencimiento (exp)',470,350,640,80,'app')
q4=d9.box('<b>4. Roles</b>\nel reclamo roles pasa a ROLE_*\nruta /api/** autenticada, el resto publico o denegado',470,480,640,80,'api')
r0=d9.box('<b>Sin token valido</b>\n401 sin detalles',1220,220,300,80,'ext')
r1=d9.box('<b>identity</b>\n/.well-known/jwks.json\nclave actual + anterior (publica)',1220,90,300,80,'infra')
d9.link(t0,q1,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); d9.link(q1,q2,'',exit=down); d9.link(q2,q3,'',exit=down); d9.link(q3,q4,'',exit=down)
d9.link(q1,r1,'JWKS',True,exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); d9.link(q2,r0,'falla',True,exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;')
d9.guia('Cada servicio decide solo si confia en un token, sin llamar a identity en cada pedido: solo lee la clave publica (en cache) y aplica los controles en orden.',
        'Cualquier falla termina igual: 401 sin explicar por que, para no darle pistas a quien prueba tokens falsos.',
        'Desde 2.11.0 esto lo hace el starter (app.infra.security.mode=resource); los tres servicios borraron su copia a mano.',
        'Flecha llena: orden de los controles. Flecha punteada: lectura o falla. Probado solo en local.')

v10=Page('Vista general 10 - microservicios E6'); v10.title('eShop - arquitectura general (unidad 4, etapa 6: ordering publica OrderPlaced por outbox a Kafka y basket vacia el carrito, solo local)')
nav10=v10.card('googlechrome','#4285F4','Navegador','usuario final',40,380,230,80)
v10.box('Docker Compose local (proyecto eshop-micro) - Render no cambia',310,40,1430,860,'group',True)
edge10=v10.card('nginx','#009639','Borde nginx :8090','sin cambios de rutas',340,350,340,140)
cat10=v10.card('springboot','#6DB33F','catalog-service','sin cambios',900,70,340,90)
bas10=v10.card('springboot','#6DB33F','basket-service','consume orders.placed.v1\nvacia el carrito si la version coincide',900,250,340,100,border='#2e7d32')
ord10=v10.card('springboot','#6DB33F','ordering-service','guarda pedido + evento (outbox)\nen una sola transaccion',900,450,340,100,border='#2e7d32')
mon10=v10.card('springboot','#6DB33F','identity (eshop-monolith)','sin cambios',900,690,340,90)
kaf10=v10.card('apachekafka','#231F20','Kafka (KRaft)','topic orders.placed.v1\nclave = orderId',1400,350,300,110,border='#2e7d32')
v10.link(nav10,edge10,'HTTP',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;')
v10.link(edge10,cat10,'',exit='exitX=1;exitY=0.1;entryX=0;entryY=0.5;'); v10.link(edge10,bas10,'',exit='exitX=1;exitY=0.35;entryX=0;entryY=0.5;'); v10.link(edge10,ord10,'checkout',exit='exitX=1;exitY=0.65;entryX=0;entryY=0.5;'); v10.link(edge10,mon10,'login',exit='exitX=1;exitY=0.95;entryX=0;entryY=0.5;')
v10.link(ord10,bas10,'lee el carrito (GET)',True,exit='exitX=0.5;exitY=0;entryX=0.5;entryY=1;')
v10.link(ord10,kaf10,'OrderPlaced (relay)',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.8;')
v10.link(kaf10,bas10,'consume',exit='exitX=0;exitY=0.2;entryX=1;entryY=0.5;')
v10.guia('Etapa 6: antes ordering llamaba por HTTP a basket para vaciar el carrito; si basket estaba caido el pedido quedaba con el carrito lleno. Ahora ordering publica un evento y basket lo procesa cuando puede.',
        'El pedido y el evento se guardan juntos en la base de ordering; un relay los pasa a Kafka. Si Kafka esta caido, el pedido se crea igual y el evento sale cuando vuelve.',
        'Flecha llena: llamada o publicacion. Flecha punteada: lectura sin efectos. Probado solo en local (compose); Render sigue con el monolito del lab 1.')

d10=Page('Detalle E6'); d10.title('Como viaja OrderPlaced (etapa 6 de la unidad 4): outbox transaccional, relay, consumidor idempotente')
d10.box('ordering-service',40,40,560,520,'group',True)
a1=d10.box('<b>1. Checkout</b>\nlee el carrito y arma el pedido',70,90,500,70,'app')
a2=d10.box('<b>2. Una transaccion</b>\nINSERT pedido + INSERT outbox_events\n(si falla, no sale ningun evento)',70,200,500,90,'infra')
a3=d10.box('<b>3. Relay</b>\nlee lotes con FOR UPDATE SKIP LOCKED,\npublica y marca SENT; reintenta con espera creciente',70,330,500,100,'infra')
d10.box('basket-service',700,40,560,520,'group',True)
b1=d10.box('<b>4. Listener</b>\nclave = ce_id; si ya lo vio, lo descarta',730,90,500,70,'app')
b2=d10.box('<b>5. clearCart(usuario, version)</b>\nsolo vacia si el carrito sigue en la version\nque se pidio',730,200,500,90,'app')
b3=d10.box('<b>6. Error</b>\n4 reintentos; JSON invalido va directo\nal topic orders.placed.v1-dlq',730,330,500,90,'ext')
kk=d10.box('<b>Kafka</b> orders.placed.v1\nCloudEvents: ce_id, ce_type, traceparent',500,610,300,70,'ext')
d10.link(a1,a2,'',exit=down); d10.link(a2,a3,'',exit=down); d10.link(a3,kk,'publica',exit='exitX=0.5;exitY=1;entryX=0.2;entryY=0;')
d10.link(kk,b1,'entrega\n(al menos una vez)',exit='exitX=0.8;exitY=0;entryX=0;entryY=0.5;'); d10.link(b1,b2,'',exit=down); d10.link(b2,b3,'falla',True,exit=down)
d10.guia('El outbox evita el problema de escribir en la base y en el broker a la vez: solo se escribe en la base, y un proceso aparte lo publica. Puede publicar dos veces, por eso el consumidor deduplica por ce_id.',
        'El id del evento sale del pedido (siempre el mismo), asi que un reintento del checkout no genera un evento distinto.',
        'Flecha llena: orden de los pasos. Flecha punteada: camino de error. Probado solo en local.')

v11=Page('Vista general 11 - microservicios E6b'); v11.title('eShop - arquitectura general (unidad 4, etapa 6b: el checkout es una saga con stock-service y payment-service, solo local)')
nav11=v11.card('googlechrome','#4285F4','Navegador','usuario final',40,380,230,80)
v11.box('Docker Compose local (proyecto eshop-micro) - Render no cambia',310,40,1430,960,'group',True)
edge11=v11.card('nginx','#009639','Borde nginx :8090','sin cambios de rutas',340,400,340,140)
cat11=v11.card('springboot','#6DB33F','catalog-service','sin cambios',900,70,340,90)
bas11=v11.card('springboot','#6DB33F','basket-service','vacia el carrito al confirmarse el pedido',900,230,340,100)
ord11=v11.card('springboot','#6DB33F','ordering-service','pedido PENDING + saga\nreserva, cobra, confirma',900,430,340,110,border='#2e7d32')
stk11=v11.card('springboot','#6DB33F','stock-service (nuevo)','reservas todo o nada\nBD propia',1380,330,320,100,border='#2e7d32')
pay11=v11.card('springboot','#6DB33F','payment-service (nuevo)','cobro simulado idempotente\nBD propia',1380,560,320,100,border='#2e7d32')
mon11=v11.card('springboot','#6DB33F','identity (eshop-monolith)','sin cambios',900,800,340,90)
kaf11=v11.card('apachekafka','#231F20','Kafka (KRaft)','orders.placed.v1 al confirmar',900,640,340,100)
v11.link(nav11,edge11,'HTTP',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;')
v11.link(edge11,cat11,'',exit='exitX=1;exitY=0.1;entryX=0;entryY=0.5;'); v11.link(edge11,bas11,'',exit='exitX=1;exitY=0.3;entryX=0;entryY=0.5;'); v11.link(edge11,ord11,'checkout',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); v11.link(edge11,mon11,'login',exit='exitX=1;exitY=0.95;entryX=0;entryY=0.5;')
v11.link(ord11,stk11,'reservar / liberar / confirmar',exit='exitX=1;exitY=0.3;entryX=0;entryY=0.7;')
v11.link(ord11,pay11,'cobrar / reembolsar / capturar',exit='exitX=1;exitY=0.7;entryX=0;entryY=0.3;')
v11.link(ord11,kaf11,'OrderPlaced (outbox)',exit='exitX=0.5;exitY=1;entryX=0.5;entryY=0;')
v11.link(kaf11,bas11,'consume',True,exit='exitX=0;exitY=0.5;entryX=0;entryY=0.8;')
v11.guia('Etapa 6b: el pedido ya no se confirma al instante. Primero se reserva el stock y se cobra; si algo falla, se deshace lo hecho y el pedido queda rechazado con su motivo.',
        'ordering coordina los pasos (saga). Las llamadas a stock y payment van con un token de servicio, no el del usuario; el carrito se vacia solo si el pedido sale.',
        'Flecha llena: llamada del checkout. Flecha punteada: evento. Probado solo en local (compose); Render sigue con el monolito del lab 1.')

d11=Page('Detalle E6b'); d11.title('Pasos de la saga del checkout (etapa 6b): que se hace, y como se deshace si algo falla')
d11.box('Camino feliz (ordering-service, un paso por vez, estado guardado en su base)',40,40,1240,330,'group',True)
s1=d11.box('<b>1. Abrir pedido</b>\nnace PENDING',70,110,200,90,'app')
s2=d11.box('<b>2. Reservar stock</b>\nstock-service',300,110,200,90,'app')
s3=d11.box('<b>3. Cobrar</b>\npayment-service',530,110,200,90,'app')
s4=d11.box('<b>4. Confirmar pedido</b>\nPUNTO DE NO RETORNO\n+ evento OrderPlaced',760,110,220,90,'infra')
s5=d11.box('<b>5. Confirmar stock</b>\nya no vuelve',1010,110,120,90,'app')
s6=d11.box('<b>6. Capturar cobro</b>',1150,110,110,90,'app')
d11.link(s1,s2,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); d11.link(s2,s3,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); d11.link(s3,s4,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); d11.link(s4,s5,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); d11.link(s5,s6,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;')
d11.box('Si falla un paso antes del punto de no retorno (se deshace en orden inverso)',40,420,1240,300,'group',True)
c3=d11.box('<b>Reembolsar</b>\nsi ya se cobro',530,500,200,90,'ext')
c2=d11.box('<b>Liberar stock</b>\nsi ya se reservo',300,500,200,90,'ext')
c1=d11.box('<b>Rechazar pedido</b>\nREJECTED + motivo',70,500,200,90,'ext')
d11.link(c3,c2,'',exit='exitX=0;exitY=0.5;entryX=1;entryY=0.5;'); d11.link(c2,c1,'',exit='exitX=0;exitY=0.5;entryX=1;entryY=0.5;')
d11.box('<b>Sin stock o tarjeta rechazada</b>: se deshace de inmediato.\n<b>Servicio caido</b>: se reintenta con espera creciente; si se agotan los intentos antes del punto de no retorno, tambien se deshace.\nDespues del punto de no retorno solo se reintenta: nunca se vuelve atras un pedido confirmado.',760,480,480,130,'infra')
d11.guia('Cada paso se puede repetir sin efecto doble: la clave que se manda a stock y payment es siempre la misma para ese pedido y paso, asi un reintento no reserva ni cobra dos veces.',
        'El punto de no retorno es el paso en que el pedido queda confirmado. Antes se deshace todo en orden inverso; despues solo se reintenta hasta terminar.',
        'Flecha llena: avance. Flechas de abajo: como se deshace. Probado solo en local.')

v12=Page('Vista general 12 - microservicios E7'); v12.title('eShop - arquitectura general (unidad 4, etapa 7: todo el trafico de la API pasa por un gateway, solo local)')
nav12=v12.card('googlechrome','#4285F4','Navegador','usuario final',40,420,230,80)
v12.box('Docker Compose local (proyecto eshop-micro) - Render no cambia',310,40,1430,1000,'group',True)
edge12=v12.card('nginx','#009639','nginx :8090','sirve la SPA\nreenvia /api y /.well-known',340,420,320,100)
gw12=v12.card('springboot','#6DB33F','gateway-service (nuevo)','valida el token, limita el checkout,\ncorta circuitos, rutea',740,400,340,120,border='#2e7d32')
cat12=v12.card('springboot','#6DB33F','catalog-service','',1250,70,340,80)
bas12=v12.card('springboot','#6DB33F','basket-service','',1250,230,340,80)
ord12=v12.card('springboot','#6DB33F','ordering-service','saga con stock y payment',1250,420,340,100)
idn12=v12.card('springboot','#6DB33F','identity (eshop-monolith)','login y JWKS',1250,830,340,80)
sp12=v12.card('springboot','#6DB33F','stock-service y payment-service','solo los llama ordering',1250,640,340,100)
v12.link(nav12,edge12,'HTTP',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;')
v12.link(edge12,gw12,'/api/**',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;')
v12.link(gw12,cat12,'products',exit='exitX=1;exitY=0.1;entryX=0;entryY=0.5;'); v12.link(gw12,bas12,'cart',exit='exitX=1;exitY=0.3;entryX=0;entryY=0.5;'); v12.link(gw12,ord12,'orders',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); v12.link(gw12,idn12,'auth',exit='exitX=1;exitY=0.9;entryX=0;entryY=0.5;')
v12.link(ord12,sp12,'saga',exit='exitX=0.5;exitY=1;entryX=0.5;entryY=0;')
v12.guia('Etapa 7: antes nginx conocia a cada servicio. Ahora conoce solo al gateway, y las reglas comunes viven ahi: token valido, limite por usuario y que pasa cuando un servicio cae.',
        'Un servicio caido solo afecta su propia ruta: el gateway responde 503 en esa ruta y el resto sigue. Los servicios siguen validando el token por su cuenta.',
        'Flecha llena: llamada HTTP. Probado solo en local (compose); Render sigue con el monolito del lab 1.')

d12=Page('Detalle E7'); d12.title('Que hace el gateway con cada peticion (etapa 7 de la unidad 4)')
d12.box('gateway-service, en orden',40,40,1240,300,'group',True)
g1=d12.box('<b>1. X-Request-Id</b>\nlo crea si falta',70,110,200,90,'app')
g2=d12.box('<b>2. Token</b>\nvalido en /api/v1;\npublico en /api/auth',300,110,200,90,'app')
g3=d12.box('<b>3. Limite</b>\nsolo POST /orders,\n30 por minuto por usuario',530,110,220,90,'app')
g4=d12.box('<b>4. Circuito y timeout</b>\nuno por servicio',780,110,200,90,'app')
g5=d12.box('<b>5. Ruta</b>\nal servicio + X-Upstream',1010,110,220,90,'infra')
d12.link(g1,g2,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); d12.link(g2,g3,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); d12.link(g3,g4,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); d12.link(g4,g5,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;')
d12.box('Respuestas propias del gateway (todas con detalle en problem+json)',40,390,1240,230,'group',True)
r1=d12.box('<b>401</b>\ntoken ausente,\nvencido o ajeno',70,460,200,90,'ext')
r2=d12.box('<b>429</b>\nmas de 30 pedidos por minuto;\nlleva Retry-After',300,460,240,90,'ext')
r3=d12.box('<b>503</b>\nel servicio no responde o tarda;\nlleva Retry-After',570,460,260,90,'ext')
d12.box('Una respuesta de error que el servicio da a proposito (por ejemplo 503 CATALOG_UNAVAILABLE del carrito) pasa tal cual y no abre el circuito: solo cuentan las fallas de conexion y los tiempos agotados.',870,440,370,130,'infra')
d12.guia('El gateway no tiene logica de negocio: no cambia cuerpos ni junta respuestas. Eso es del BFF (etapa 8).',
        'Los pasos van en orden: primero se identifica la peticion, luego el token, luego el limite, y recien despues se llama al servicio, con su propio circuito.',
        'Flecha llena: orden de los pasos. Cajas de abajo: respuestas que genera el propio gateway. Probado solo en local.')

v13=Page('Vista general 13 - microservicios E8'); v13.title('eShop - arquitectura general (unidad 4, etapa 8: BFF con GraphQL y gRPC entre stock y ordering, solo local)')
nav13=v13.card('googlechrome','#4285F4','Navegador','usuario final',40,420,230,80)
v13.box('Docker Compose local (proyecto eshop-micro) - Render no cambia',310,40,1430,1060,'group',True)
edge13=v13.card('nginx','#009639','nginx :8090','SPA, /api, /graphql, /.well-known',340,420,320,100)
gw13=v13.card('springboot','#6DB33F','gateway-service','token, limite, circuitos, rutas',740,400,340,120)
bff13=v13.card('springboot','#6DB33F','bff-service (nuevo)','GraphQL de lectura; lee de catalog,\nbasket y ordering por REST',740,720,340,120,border='#E10098')
cat13=v13.card('springboot','#6DB33F','catalog-service','',1250,70,340,80)
bas13=v13.card('springboot','#6DB33F','basket-service','',1250,230,340,80)
ord13=v13.card('springboot','#6DB33F','ordering-service','saga; stock por REST o gRPC',1250,420,340,100)
stk13=v13.card('springboot','#6DB33F','stock-service','REST y gRPC (nuevo)',1250,640,340,100)
pay13=v13.card('springboot','#6DB33F','payment-service','solo REST (lo llama ordering)',1250,800,340,80)
idn13=v13.card('springboot','#6DB33F','identity (eshop-monolith)','login y JWKS',1250,940,340,80)
v13.link(nav13,edge13,'HTTP',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;')
v13.link(edge13,gw13,'/api  /graphql',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;')
v13.link(gw13,cat13,'products',exit='exitX=1;exitY=0.1;entryX=0;entryY=0.5;'); v13.link(gw13,bas13,'cart',exit='exitX=1;exitY=0.3;entryX=0;entryY=0.5;'); v13.link(gw13,ord13,'orders',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); v13.link(gw13,idn13,'auth',exit='exitX=1;exitY=0.9;entryX=0;entryY=0.5;')
v13.link(gw13,bff13,'/graphql',exit='exitX=0.5;exitY=1;entryX=0.5;entryY=0;')
v13.link(ord13,stk13,'REST o gRPC',exit='exitX=0.5;exitY=1;entryX=0.5;entryY=0;')
v13.guia('Etapa 8: la pantalla pide por GraphQL solo lo que muestra (por ejemplo el carrito con el producto de cada linea) y el BFF junta catalogo, carrito y pedidos. Escribir sigue siendo REST.',
        'Entre ordering y stock la llamada puede ir por REST o por gRPC con una sola configuracion (app.clients.stock.transport); el resultado de la saga es el mismo.',
        'Flecha llena: llamada. Probado solo en local (compose); Render sigue con el monolito del lab 1.')

d13=Page('Detalle E8'); d13.title('Etapa 8: consulta GraphQL del carrito y transporte elegible hacia stock')
d13.box('Una consulta GraphQL de carrito con producto',40,40,1240,300,'group',True)
q1=d13.box('<b>1. Gateway</b>\nvalida el token y pasa /graphql al BFF',70,110,220,90,'app')
q2=d13.box('<b>2. BFF</b>\npide el carrito a basket',320,110,220,90,'app')
q3=d13.box('<b>3. BFF</b>\npide cada producto distinto a catalog\nen paralelo, sin repetir',570,110,260,90,'app')
q4=d13.box('<b>4. Respuesta</b>\nsolo los campos pedidos',860,110,200,90,'infra')
d13.box('Si catalog falla: el producto queda en null con un error UPSTREAM_UNAVAILABLE y el resto de la respuesta sigue',1090,90,170,130,'ext')
d13.link(q1,q2,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); d13.link(q2,q3,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); d13.link(q3,q4,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;')
d13.box('Transporte de ordering hacia stock, por configuracion',40,390,1240,260,'group',True)
t1=d13.box('<b>Puerto de salida</b>\nStockClient (el dominio no cambia)',70,460,260,90,'app')
t2=d13.box('<b>app.clients.stock.transport=rest</b>\nadaptador HTTP (por defecto)',400,430,300,70,'infra')
t3=d13.box('<b>app.clients.stock.transport=grpc</b>\nadaptador gRPC, mismo token,\ndeadline de 2 s',400,520,300,90,'infra')
d13.link(t1,t2,'',exit='exitX=1;exitY=0.3;entryX=0;entryY=0.5;'); d13.link(t1,t3,'',exit='exitX=1;exitY=0.7;entryX=0;entryY=0.5;')
d13.box('Medido con k6 (45 s, 8 usuarios, unos 105 pedidos): mediana de confirmacion 1,0 s con REST y 0,72 s con gRPC; el tiempo lo domina el sondeo de la saga, no el transporte',760,430,480,170,'ext')
d13.guia('Arriba: el BFF une los datos de varios servicios en una sola consulta y degrada por campo. Abajo: cambiar de REST a gRPC es una variable de entorno, no codigo.',
        'La diferencia medida entre REST y gRPC es chica; por eso REST sigue como valor por defecto y gRPC queda disponible.',
        'Flecha llena: orden de los pasos o eleccion de adaptador. Probado solo en local.')

# Etapa 9 de la unidad 4: lecturas que cruzan servicios sin N+1
v14=Page('Vista general 14 - microservicios E9'); v14.title('eShop - arquitectura general (unidad 4, etapa 9: lecturas que cruzan servicios sin N+1, solo local)')
nav14=v14.card('googlechrome','#4285F4','Navegador','usuario final',40,300,230,80)
v14.box('Docker Compose local (proyecto eshop-micro) - Render no cambia',310,40,1430,640,'group',True)
edge14=v14.card('nginx','#009639','nginx :8090','SPA, /api, /graphql',340,300,320,100)
gw14=v14.card('springboot','#6DB33F','gateway-service','/orders/{id}/detail va al BFF',740,280,340,120)
bff14=v14.card('springboot','#6DB33F','bff-service','detalle del pedido: junta pedido\ny productos en una pasada',740,480,340,120,border='#E10098')
cat14=v14.card('springboot','#6DB33F','catalog-service','GET /products/by-ids (nuevo)\nuna sola consulta SQL, hasta 100',1250,100,340,110)
ord14=v14.card('springboot','#6DB33F','ordering-service','el pedido: lo comprado, con su\nprecio y nombre al comprar',1250,480,340,110)
k14=v14.card('k6','#7D64FF','k6 (profile load)','rest-n, by-ids, graphql, detail',40,520,230,80)
v14.link(nav14,edge14,'HTTP',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); v14.link(edge14,gw14,'/api',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;')
v14.link(gw14,bff14,'detail',exit='exitX=0.5;exitY=1;entryX=0.5;entryY=0;'); v14.link(gw14,cat14,'products',exit='exitX=1;exitY=0.2;entryX=0;entryY=0.5;')
v14.link(bff14,ord14,'1 pedido',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); v14.link(bff14,cat14,'2 by-ids (una vez)',exit='exitX=1;exitY=0.2;entryX=0;entryY=0.8;')
v14.link(k14,edge14,'',True,exit='exitX=0.5;exitY=0;entryX=0;entryY=1;')
v14.guia('Etapa 9: un detalle de pedido junta datos de dos servicios. Pedir cada producto por separado es un N+1 por la red (20 lineas, 21 llamadas); por ids son 2.',
        'Lo comprado (ordering) es la fuente de verdad; el catalogo solo lo enriquece. Si catalog cae, el detalle sale igual con partial: true.',
        'Flecha llena: llamada. k6 simula usuarios para comparar estrategias (no existe en produccion). Probado solo en local.')

d14=Page('Detalle E9'); d14.title('Etapa 9: el detalle compuesto y por que por ids rinde mas')
d14.box('GET /api/v1/orders/{id}/detail',40,40,1240,300,'group',True)
a1=d14.box('<b>1. Gateway</b>\nvalida el token y manda la ruta al BFF',70,110,220,90,'app')
a2=d14.box('<b>2. BFF</b>\npide el pedido a ordering',320,110,220,90,'app')
a3=d14.box('<b>3. BFF</b>\npide a catalog todos los productos\ndel pedido en una sola llamada',570,110,260,90,'app')
a4=d14.box('<b>4. Respuesta</b>\npedido + datos de hoy del catalogo',860,110,200,90,'infra')
d14.box('Si catalog falla: el pedido se devuelve con partial: true y catalog.status = UNAVAILABLE por linea',1090,90,170,130,'ext')
d14.link(a1,a2,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); d14.link(a2,a3,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); d14.link(a3,a4,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;')
d14.box('Cuatro formas de leer datos de otro servicio',40,390,1240,260,'group',True)
b1=d14.box('<b>Por ids</b>\ncatalog responde un lote con una sola consulta SQL (un test cuenta las sentencias)',70,450,270,110,'app')
b2=d14.box('<b>Composicion en el BFF</b>\nuna llamada extra tolerable: es la opcion de hoy para el detalle',370,450,270,110,'app')
b3=d14.box('<b>GraphQL</b>\npara quien elige campos; comparte los casos de uso',670,450,270,110,'app')
b4=d14.box('<b>Read model con eventos</b>\nsolo si la llamada cruzada es la ruta critica y el origen cae o es lento',970,450,290,110,'infra')
d14.box('Medido con k6 (5 usuarios, 20 s): leer los 9 productos por ids rinde unas 5 veces mas lecturas completas que producto por producto',70,580,1190,50,'ext')
d14.guia('Arriba: el camino de una consulta de detalle y como degrada si el catalogo cae. Abajo: cuatro formas de resolver una lectura que cruza servicios y cuando conviene cada una.',
        'El read model no se implemento para el detalle: se decide con mediciones, no antes. Si se implemento para el ranking de ventas (etapa 10).',
        'Probado con e2e de punta a punta y con k6; la maquina local es lenta, sirve la proporcion y no los numeros absolutos.')

# Etapa 10 de la unidad 4: publish/subscribe con RabbitMQ y escalado con estado
v15=Page('Vista general 15 - microservicios E10'); v15.title('eShop - arquitectura general (unidad 4, etapa 10: publish/subscribe con RabbitMQ y ordering en alta disponibilidad, solo local)')
nav15=v15.card('googlechrome','#4285F4','Navegador','usuario final',40,380,230,80)
v15.box('Docker Compose local (proyecto eshop-micro) - Render no cambia',310,40,1600,900,'group',True)
edge15=v15.card('nginx','#009639','nginx :8090','SPA y /api',340,380,300,100)
gw15=v15.card('springboot','#6DB33F','gateway-service','rutas y token',720,380,300,100)
ordA=v15.card('springboot','#6DB33F','ordering-service A','saga + outbox con publicador\nverificable',1100,380,340,110)
ordB=v15.card('springboot','#6DB33F','ordering-service B','segunda instancia; el estado\nvive en la base con lease',1100,200,340,110)
rab=v15.box('<b>RabbitMQ</b>\nexchange fanout orders.placed.v1\n(duradero)',1100,620,340,120,'infra')
bas15=v15.card('springboot','#6DB33F','basket-service','cola propia + cola de muertos\nInbox: vacia el carrito',1520,560,340,110)
cat15=v15.card('springboot','#6DB33F','catalog-service','cola propia + cola de muertos\nInbox: ranking de ventas',1520,720,340,110)
pg15=v15.box('<b>PostgreSQL</b>\nbase de cada servicio\ncatalog.product_sales',1520,160,300,110,'db',shape='db')
v15.link(nav15,edge15,'HTTP',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); v15.link(edge15,gw15,'/api',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;')
v15.link(gw15,ordB,'orders',exit='exitX=1;exitY=0.2;entryX=0;entryY=0.5;'); v15.link(gw15,ordA,'orders',exit='exitX=1;exitY=0.6;entryX=0;entryY=0.5;')
v15.link(ordA,rab,'OrderPlaced',exit='exitX=0.5;exitY=1;entryX=0.5;entryY=0;',dashed=False)
v15.link(rab,bas15,'su cola',exit='exitX=1;exitY=0.3;entryX=0;entryY=0.5;'); v15.link(rab,cat15,'su cola',exit='exitX=1;exitY=0.7;entryX=0;entryY=0.5;')
v15.link(cat15,pg15,'JDBC',exit='exitX=1;exitY=0.2;entryX=0.5;entryY=1;')
v15.guia('Etapa 10: ordering publica un evento y cada suscriptor lo recibe en su propia cola; agregar un tercero es declarar una cola, el publicador no cambia.',
         'Dos instancias de ordering detras del borde: si una cae a mitad de un checkout, la otra retoma la saga desde la base (lease). El broker se elige con MESSAGING_BROKER=kafka|rabbit; kafka sigue por defecto.',
         'Flecha llena: llamada o mensaje. Probado solo en local (compose con compose.rabbit.yml y compose.ha.yml).')

d15=Page('Detalle E10'); d15.title('Etapa 10: un evento, dos suscriptores independientes y que pasa cuando algo falla')
d15.box('Camino de OrderPlaced',40,40,1480,300,'group',True)
p1=d15.box('<b>1. Outbox</b>\nel pedido y el evento se guardan\nen la misma transaccion',70,110,230,100,'app')
p2=d15.box('<b>2. Publicador verificable</b>\nconfirms, mandatory y returns:\nsin cola enlazada cuenta como fallo',340,110,270,100,'app')
p3=d15.box('<b>3. Exchange fanout</b>\norders.placed.v1',650,110,200,100,'infra')
p4=d15.box('<b>4. Cola de basket</b>\nInbox + ACK despues del commit',890,70,280,80,'app')
p5=d15.box('<b>4. Cola de catalog</b>\nInbox + ranking de ventas',890,180,280,80,'app')
p6=d15.box('Mensaje que falla 3 veces: va a la cola de muertos <cola>.dlq sin dejar marca, asi no frena la cola',1200,90,290,150,'ext')
d15.link(p1,p2,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); d15.link(p2,p3,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;')
d15.link(p3,p4,'',exit='exitX=1;exitY=0.3;entryX=0;entryY=0.5;'); d15.link(p3,p5,'',exit='exitX=1;exitY=0.7;entryX=0;entryY=0.5;')
d15.box('Escalado con estado: dos instancias de ordering',40,390,1480,260,'group',True)
e1=d15.box('<b>Balanceador</b>\nreparte y hace failover',70,470,250,90,'app')
e2=d15.box('<b>Instancia A</b>\ntrabajador de la saga',380,430,250,80,'app')
e3=d15.box('<b>Instancia B</b>\ntrabajador de la saga',380,540,250,80,'app')
e4=d15.box('<b>PostgreSQL</b>\nsaga_instances con lease\n(SKIP LOCKED)',700,470,260,100,'db',shape='db')
d15.box('Si A cae con una saga a medias, su lease vence y B la retoma; el paso debe ser idempotente. Probado con e2e que mata una instancia en pleno checkout',1010,440,480,170,'ext')
d15.link(e1,e2,'',exit='exitX=1;exitY=0.3;entryX=0;entryY=0.5;'); d15.link(e1,e3,'',exit='exitX=1;exitY=0.7;entryX=0;entryY=0.5;')
d15.link(e2,e4,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.3;'); d15.link(e3,e4,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.7;')
d15.guia('Arriba: el camino de un evento desde que se guarda hasta que lo aplica cada suscriptor, y donde caen los que fallan. Abajo: como dos instancias comparten la saga sin pisarse.',
         'El orden entre pedidos distintos no esta garantizado y el ranking es eventualmente consistente. Un mensaje repetido cuenta una vez gracias al Inbox.',
         'Flecha llena: orden de los pasos. Probado con e2e en local: pub/sub 4 de 4 y alta disponibilidad 1 de 1.')

# Etapa 11 de la unidad 4: cache hibrida y saga observable
v16=Page('Vista general 16 - microservicios E11'); v16.title('eShop - arquitectura general (unidad 4, etapa 11: cache hibrida en catalog y saga observable, solo local)')
nav16=v16.card('googlechrome','#4285F4','Navegador','usuario final',40,380,230,80)
v16.box('Docker Compose local (proyecto eshop-micro) - Render no cambia',310,40,1500,900,'group',True)
edge16=v16.card('nginx','#009639','nginx :8090','SPA y /api',340,380,300,100)
gw16=v16.card('springboot','#6DB33F','gateway-service','rutas y token',720,380,300,100)
catA=v16.card('springboot','#6DB33F','catalog-service A','L1 Caffeine local (30 s)\nPUT /products/{id}/price: ADMIN',1100,140,340,120)
catB=v16.card('springboot','#6DB33F','catalog-service B (18081)','L1 Caffeine local (30 s)',1100,300,340,100)
red=v16.card('redis','#DC382D','Redis (L2 compartido)','AOF cada segundo\ncanal app:cache:invalidate',1540,220,240,120)
pg16=v16.box('<b>PostgreSQL</b>\nbase de catalog',1540,420,240,100,'db',shape='db')
ord16=v16.card('springboot','#6DB33F','ordering-service','saga con metricas saga.step\ny saga.instances',1100,620,340,110)
gra=v16.box('<b>Grafana (perfil obs)</b>\nalerta: sagas FAILED > 0\npor mas de 5 minutos',1540,640,240,100,'infra')
v16.link(nav16,edge16,'HTTP',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); v16.link(edge16,gw16,'/api',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;')
v16.link(gw16,catA,'products',exit='exitX=1;exitY=0.2;entryX=0;entryY=0.5;'); v16.link(gw16,ord16,'orders',exit='exitX=1;exitY=0.9;entryX=0;entryY=0.5;')
v16.link(catA,red,'L2 + aviso',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.3;'); v16.link(catB,red,'L2 + aviso',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.7;')
v16.link(red,pg16,'si falta',exit='exitX=0.5;exitY=1;entryX=0.5;entryY=0;',dashed=True)
v16.link(ord16,gra,'metricas OTLP',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;',dashed=True)
v16.guia('Etapa 11: cada instancia de catalog lee de su memoria (L1) y, si falta, de Redis (L2). Un cambio de precio hecho en una instancia avisa a las otras por Redis para que olviden su copia.',
         'Si el aviso se pierde, el L1 se corrige solo al vencer (30 s): esa es la ventana de desactualizacion y se elige por negocio. Apagada por defecto; compose.hybrid.yml la enciende.',
         'Flecha llena: llamada. Flecha punteada: lectura de respaldo (Redis a la base) y metricas hacia Grafana. Probado solo en local.')

d16=Page('Detalle E11'); d16.title('Etapa 11: un cambio de precio de punta a punta y como se alerta una saga atascada')
d16.box('PUT /api/v1/products/{id}/price en la instancia A',40,40,1480,300,'group',True)
c1=d16.box('<b>1. Solo ADMIN</b>\n@PreAuthorize; sin rol: 403',70,110,210,90,'app')
c2=d16.box('<b>2. Base</b>\nse actualiza el precio',310,110,210,90,'app')
c3=d16.box('<b>3. Invalidacion</b>\nA borra el detalle y el listado\nde Redis y publica el aviso',550,110,260,90,'app')
c4=d16.box('<b>4. Instancia B</b>\nrecibe el aviso y borra su L1',850,110,230,90,'infra')
c5=d16.box('<b>5. Proxima lectura</b>\nen B va a Redis y, si falta, a la base',1110,110,260,90,'infra')
d16.box('Descubierto al implementarlo: Spring Data Redis 4.x escribe en segundo plano y un borrado podia no verse en la lectura siguiente. Se corrigio con escrituras inmediatas en el starter (2.25.0)',70,230,1300,80,'ext')
d16.link(c1,c2,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); d16.link(c2,c3,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;')
d16.link(c3,c4,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); d16.link(c4,c5,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;')
d16.box('Saga observable (ecosistema 2.26.0)',40,390,1480,260,'group',True)
s1=d16.box('<b>Cada paso</b>\ntimer saga.step por tipo, paso,\nclase y resultado',70,460,270,100,'app')
s2=d16.box('<b>Cada estado</b>\ngauge saga.instances\n(FAILED = espera a una persona)',380,460,270,100,'app')
s3=d16.box('<b>Alerta de Grafana</b>\nsaga_instances FAILED > 0\npor mas de 5 minutos',690,460,260,100,'infra')
s4=d16.box('<b>Una persona</b>\nlista con stuck() y destraba\ncon resume() o cancel()',990,460,270,100,'ext')
d16.link(s1,s2,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); d16.link(s2,s3,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); d16.link(s3,s4,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;')
d16.box('Una senal que llega antes del paso de espera ya no se pierde; el health informa las atascadas y no entra en liveness ni readiness',1290,440,220,140,'ext')
d16.guia('Arriba: lo que pasa cuando un administrador cambia un precio con dos instancias de catalog. Abajo: como se mide una saga y quien se entera cuando se atasca.',
         'Medida con k6: no se pudo distinguir Redis solo de la cache hibrida (ruido de la maquina); la decision se apoya en el diseno y en que e2e prueba que el cambio se ve en la otra instancia en segundos.',
         'Flecha llena: orden de los pasos. Probado en local: e2e de cache hibrida 3 de 3; la alerta se probo hasta su carga en Grafana, no disparada.')

out=pathlib.Path(sys.argv[1])
out.write_text('<mxfile>'+''.join(p.xml(i) for i,p in enumerate([v5,d5,v6,d6,v7,d7,v8,d8,v9,d9,v10,d10,v11,d11,v12,d12,v13,d13,v14,d14,v15,d15,v16,d16]))+'</mxfile>',encoding='utf-8')
