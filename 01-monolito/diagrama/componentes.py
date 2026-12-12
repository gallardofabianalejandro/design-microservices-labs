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
# Etapa 1
a=Page('Detalle Monolito'); a.title('Etapa 1 - Monolito con paginas del servidor (commit e201fe1)')
nav=a.box('Navegador (paginas HTML + htmx)',370,60,300,50,'front')
a.box('eshop-monolith (un solo proceso Spring Boot)',20,140,1000,470,'group',True)
sec=a.box('infrastructure.config\nWebSecurityConfig / OpenSecurityConfig',60,180,260,60,'infra')
web=a.box('api.web\nWebController (Thymeleaf) · ShopController\nShopExceptionHandler',340,180,360,70,'api')
uc=a.box('application.usecase\nCatalogUseCaseImpl · CartUseCaseImpl · CheckoutUseCaseImpl',260,300,520,60,'app')
po=a.box('domain.port.out\nProductRepository · CartRepository · OrderRepository',260,410,520,60,'port')
ad=a.box('infrastructure.persistence\nJpaProduct / JpaCart / JpaOrder RepositoryAdapter (Spring Data JPA)',260,520,520,60,'infra')
db=a.box('PostgreSQL\nschema public · Flyway V1-V2',420,660,200,90,'db',shape='db')
a.link(nav,web,'',exit=down); a.link(sec,web,'protege',True); a.link(web,uc,'domain.port.in',exit=down); a.link(uc,po,exit=down); a.link(ad,po,'implementa',True); a.link(ad,db,'',exit=down)

# Etapa 2
b=Page('Detalle 3 capas'); b.title('Etapa 2 - SPA + API REST + PostgreSQL (commit d8f5089)')
nav=b.box('Navegador',420,60,260,40,'front')
spa=b.box('Static Site (Angular 22)\ncatalogo · carrito · checkout · pedidos · login\nAuthService + interceptores\nllama a /api/* por rewrite (mismo origen)',340,130,420,70,'front')
b.box('API eshop-monolith /api/v1 (por capas)',20,240,1100,490,'group',True)
sec=b.box('infrastructure.config\nJwtSecurityConfig (JWT)',50,285,220,60,'infra')
ctl=b.box('api.rest\nAuth · Registration · Product · Cart · Order Controller\nApiExceptionHandler (RFC 9457) · ETags',300,280,500,70,'api')
uc=b.box('application.usecase\nAuthUseCaseImpl · CatalogUseCaseImpl · CartUseCaseImpl · CheckoutUseCaseImpl',260,400,580,60,'app')
po=b.box('domain.port.out\nUser · Product · Cart · Order Repository · IdempotencyGuard · PasswordHasher · TokenIssuer',230,510,640,60,'port')
ad=b.box('infrastructure.persistence\nAdaptadores JPA · StoreIdempotencyGuard',230,620,380,70,'infra')
se=b.box('infrastructure.security\nBcryptPasswordHasher · JwtTokenIssuerAdapter',640,620,330,70,'infra')
db=b.box('PostgreSQL\nschema public · Flyway V1-V4',320,770,200,90,'db',shape='db')
b.link(nav,spa,exit=down); b.link(spa,ctl,'',exit=down); b.link(sec,ctl,'protege',True); b.link(ctl,uc,'domain.port.in',exit=down); b.link(uc,po,exit=down); b.link(ad,po,'implementa',True); b.link(se,po,'implementa',True); b.link(ad,db,'',exit=down)

# Etapa 3
m=Page('Detalle Modulith'); m.title('Etapa 3 - Monolito modular + cache Redis')
nav=m.box('Navegador',680,60,240,40,'front')
spa=m.box('Static Site (Angular)\nrewrite /api/* a la API',640,130,320,50,'front')
api=m.box('API eshop-monolith (un proceso, 1..N instancias)',20,220,1560,430,'group',True)
mods={}
data=[('identity','AuthController · RegistrationController','AuthUseCaseImpl','Login · RefreshToken · RegisterUser','UserRepository · PasswordHasher · TokenIssuer','JPA · BCrypt · JWT'),
      ('catalog','ProductController','CatalogUseCaseImpl\n@Cacheable','ListProducts · GetProduct','ProductRepository','JPA · CacheConfig'),
      ('basket','CartController','CartUseCaseImpl','GetCart · SetQuantity · Remove · ClearCart','CartRepository','JPA'),
      ('ordering','OrderController','CheckoutUseCaseImpl','Checkout · ListOrders · GetOrder','OrderRepository · IdempotencyGuard','JPA · IdempotencyStore')]
for i,(name,ctl,uc,pin,pout,inf) in enumerate(data):
    x=40+i*400
    g=m.box(f'modulo {name}',x,260,300,310,'group',True)
    c=m.box('api\n'+ctl,x+15,295,270,50,'api')
    u=m.box('application\n'+uc,x+15,365,270,50,'app')
    p=m.box('domain.port.in: '+pin+'\ndomain.port.out: '+pout,x+15,435,270,60,'port')
    f=m.box('infrastructure\n'+inf,x+15,510,270,45,'infra')
    m.link(c,u,exit=down); m.link(u,p,exit=down); m.link(f,p,'',True)
    mods[name]=(g,u,f)
m.box('shared: ProblemFactory · ApiExceptionHandler · @ApiV1 · Paged',540,590,520,35,'port')
m.link(nav,spa,exit=down); m.link(spa,api,'HTTP + JWT',exit=down)
m.link(mods['basket'][0],mods['catalog'][0],'GetProduct',exit='exitX=0;exitY=0.42;entryX=1;entryY=0.42;')
m.link(mods['ordering'][0],mods['basket'][0],'GetCart\nClear',exit='exitX=0;exitY=0.42;entryX=1;entryY=0.42;')
redis=m.box('Redis / Key Value\ncache products (5 min)\nsi cae, se lee de la base',330,730,260,100,'ext',shape='db')
m.link(mods['catalog'][0],redis,'solo catalog: cache',exit='exitX=0.04;exitY=1;entryX=0.5;entryY=0;')
pg=m.box('PostgreSQL · Flyway V1-V5\nschemas: identity | catalog | basket | ordering | public (idempotency_keys)',760,730,820,100,'db',shape='db')
m.link(api,pg,'cada modulo usa solo su schema',exit='exitX=0.74;exitY=1;entryX=0.5;entryY=0;')

# Vista general
v=Page('Vista general Modulith'); v.title('eShop - arquitectura general (etapa 3: monolito modular + cache, desplegado en Render)')
nav=v.card('googlechrome','#4285F4','Navegador','usuario final',40,230,230,80)
v.box('Render (nube)',330,80,1230,560,'group',True)
v.icon('render','#000000',1500,92,40)
spa=v.card('angular','#DD0031','Static Site - Angular 22','Tailwind 4 · catalogo, carrito,\ncheckout, pedidos, login\nrewrite /api/* (mismo origen)',360,215,290,110)
api=v.box('Web Service eshop-monolith (imagen Docker · plan free)',720,120,520,490,'group',True)
v.card('springboot','#6DB33F','Spring Boot 4.2','arquitectura hexagonal · API /api/v1\nETag · Idempotency-Key · RFC 9457',740,160,480,80)
v.card('jsonwebtokens','#000000','Seguridad','JWT en memoria + refresh en cookie HttpOnly',740,255,480,60,'#888888')
mods=[('identity','registro, login, tokens'),('ordering','checkout idempotente'),('catalog','productos · @Cacheable'),('basket','carrito versionado')]
m_ids={}
for k,(n,d) in enumerate(mods):
    m_ids[n]=v.box(f'<b>modulo {n}</b>\n{d}',740+(k%2)*270,335+(k//2)*90,210,60,'api')
v.link(m_ids['basket'],m_ids['catalog'],'GetProduct',exit='exitX=0;exitY=0.5;entryX=1;entryY=0.5;')
v.link(m_ids['ordering'],m_ids['basket'],'GetCart',exit='exitX=0.5;exitY=1;entryX=0.5;entryY=0;')
v.card('openjdk','#437291','Java 25','virtual threads',740,525,230,60,'#888888')
v.card('flyway','#CC0200','Flyway','migraciones V1-V5',990,525,230,60,'#888888')
pg=v.card('postgresql','#4169E1','PostgreSQL 18','schemas identity · catalog\nbasket · ordering · public',1290,300,250,100)
rd=v.card('redis','#FF4438','Key Value (Valkey/Redis)','cache del catalogo, 5 min\nsi cae, se lee de la base',1290,440,250,100)
v.link(nav,spa,'HTTPS',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); v.link(spa,api,'/api/*',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.31;')
v.link(api,pg,'JDBC',exit='exitX=1;exitY=0.47;entryX=0;entryY=0.5;'); v.link(api,rd,'cache',exit='exitX=1;exitY=0.76;entryX=0;entryY=0.5;')
v.box('Entrega',40,690,900,170,'group',True)
gh=v.card('github','#181717','GitHub','codigo, render.yaml\ny starters (Packages)',70,740,250,90)
hub=v.card('docker','#2496ED','Docker Hub','imagen eshop-monolith\n(Jib: task push_image)',640,740,270,90)
mv=v.card('apachemaven','#C71A36','Maven','build + 124 tests',380,750,200,70)
v.link(gh,mv,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); v.link(mv,hub,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;')
v.link(hub,api,'despliegue',exit='exitX=0.78;exitY=0;entryX=0.18;entryY=1;')
v.link(gh,spa,'build del front',True,exit='exitX=0.5;exitY=0;entryX=0.5;entryY=1;')
v.box('Escalado probado en local (compose.scale.yml)',980,690,580,170,'group',True)
ng=v.card('nginx','#009639','nginx','balanceador',1000,740,190,90)
i1=v.card('springboot','#6DB33F','instancia 1','misma imagen',1290,725,200,55)
i2=v.card('springboot','#6DB33F','instancia 2','misma imagen',1290,795,200,55)
v.link(ng,i1,'',exit='exitX=1;exitY=0.3;entryX=0;entryY=0.5;'); v.link(ng,i2,'',exit='exitX=1;exitY=0.7;entryX=0;entryY=0.5;')

# Vista general de las etapas anteriores
def entrega(p,y,tests,imagen):
    p.box('Entrega',40,y,900,170,'group',True)
    gh=p.card('github','#181717','GitHub','codigo y starters\n(Packages)',70,y+50,250,90)
    mv=p.card('apachemaven','#C71A36','Maven',tests,380,y+60,200,70)
    hub=p.card('docker','#2496ED','Docker','imagen eshop-monolith\n'+imagen,640,y+50,270,90)
    p.link(gh,mv,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); p.link(mv,hub,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;')
    return gh,hub

v1=Page('Vista general Monolito'); v1.title('eShop - vista general (etapa 1: monolito con paginas del servidor)')
nav=v1.card('googlechrome','#4285F4','Navegador','paginas HTML',40,250,230,80)
api=v1.box('eshop-monolith (un solo proceso)',360,90,520,500,'group',True)
v1.card('springboot','#6DB33F','Spring Boot 4.2','arquitectura hexagonal por capas',380,130,480,70)
v1.card('thymeleaf','#005F0F','Thymeleaf','paginas generadas en el servidor',380,215,230,80)
v1.card('htmx','#3366CC','htmx','fragmentos sin recargar',630,215,230,80)
v1.box('<b>Casos de uso</b>\ncatalogo · carrito · checkout',380,320,480,60,'app')
v1.box('<b>Puertos y adaptadores JPA</b>\nproductos · carritos · pedidos',380,400,480,60,'infra')
v1.card('openjdk','#437291','Java 25','virtual threads',380,490,230,60,'#888888')
v1.card('flyway','#CC0200','Flyway','migraciones V1-V2',630,490,230,60,'#888888')
pg=v1.card('postgresql','#4169E1','PostgreSQL','un solo schema (public)',980,380,260,90)
v1.link(nav,api,'HTTP',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.4;'); v1.link(api,pg,'JDBC',exit='exitX=1;exitY=0.67;entryX=0;entryY=0.5;')
gh,hub=entrega(v1,640,'build + tests','(un solo artefacto)')

v2=Page('Vista general 3 capas'); v2.title('eShop - vista general (etapa 2: SPA + API REST + PostgreSQL, desplegado en Render)')
nav=v2.card('googlechrome','#4285F4','Navegador','usuario final',40,230,230,80)
v2.box('Render (nube)',330,80,1230,560,'group',True); v2.icon('render','#000000',1500,92,40)
spa=v2.card('angular','#DD0031','Static Site - Angular 22','Tailwind 4 · catalogo, carrito,\ncheckout, pedidos, login\nrewrite /api/* (mismo origen)',360,215,290,110)
api=v2.box('Web Service eshop-monolith (imagen Docker · plan free)',720,120,520,490,'group',True)
v2.card('springboot','#6DB33F','Spring Boot 4.2','arquitectura hexagonal por capas · /api/v1\nETag · Idempotency-Key · RFC 9457',740,160,480,80)
v2.card('jsonwebtokens','#000000','Seguridad','JWT en memoria + refresh en cookie HttpOnly',740,255,480,60,'#888888')
v2.box('<b>Casos de uso</b>\nidentidad · catalogo · carrito · checkout',740,340,480,60,'app')
v2.box('<b>Puertos y adaptadores</b>\nJPA · BCrypt · JWT · idempotencia',740,420,480,60,'infra')
v2.card('openjdk','#437291','Java 25','virtual threads',740,525,230,60,'#888888')
v2.card('flyway','#CC0200','Flyway','migraciones V1-V4',990,525,230,60,'#888888')
pg=v2.card('postgresql','#4169E1','PostgreSQL 18','un solo schema (public)',1290,370,250,90)
v2.link(nav,spa,'HTTPS',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); v2.link(spa,api,'/api/*',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.31;')
v2.link(api,pg,'JDBC',exit='exitX=1;exitY=0.6;entryX=0;entryY=0.5;')
gh,hub=entrega(v2,690,'build + 116 tests','en Docker Hub (Jib)')
v2.link(hub,api,'despliegue',exit='exitX=0.78;exitY=0;entryX=0.18;entryY=1;'); v2.link(gh,spa,'build del front',True,exit='exitX=0.5;exitY=0;entryX=0.5;entryY=1;')

# Etapa 4: escalado horizontal (las paginas anteriores no se tocan)
v4=Page('Vista general Escalado'); v4.title('eShop - vista general (etapa 4: escalado horizontal con balanceador, probado en local)')
k=v4.card('k6','#7D64FF','k6','40 usuarios virtuales\ncatalogo · carrito · pedido',40,270,260,100)
nx=v4.card('nginx','#009639','nginx - balanceador','round robin · failover\n(least_conn, ip_hash, ponderado, hash)',400,270,300,100)
n1=v4.card('springboot','#6DB33F','api-1','1 CPU · sin estado\nmisma imagen Docker',830,150,260,100)
n2=v4.card('springboot','#6DB33F','api-2','1 CPU · sin estado\nmisma imagen Docker',830,390,260,100)
pg=v4.card('postgresql','#4169E1','PostgreSQL','carritos, pedidos,\nidempotencia',1220,150,260,100)
rd=v4.card('redis','#FF4438','Redis','cache del catalogo\ncompartida',1220,390,260,100)
v4.link(k,nx,'HTTP',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;')
v4.link(nx,n1,'',exit='exitX=1;exitY=0.25;entryX=0;entryY=0.5;'); v4.link(nx,n2,'',exit='exitX=1;exitY=0.75;entryX=0;entryY=0.5;')
v4.link(n1,pg,'JDBC',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;'); v4.link(n2,rd,'cache',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;')
v4.link(n1,rd,'',exit='exitX=1;exitY=0.8;entryX=0;entryY=0.2;'); v4.link(n2,pg,'',exit='exitX=1;exitY=0.2;entryX=0;entryY=0.8;')
v4.box('<b>Medido (40 usuarios, 60 s, sin errores)</b>\n1 instancia 0,5 CPU: 49 pet/s · 1 instancia 1 CPU: 166 pet/s\n2 instancias 0,5 CPU: 54 pet/s · 2 instancias 1 CPU: 335 pet/s\nCon 3 min de calentamiento a 0,5 CPU: 83 -> 144 pet/s',400,540,690,110,'db')

d4=Page('Detalle Escalado'); d4.title('eShop - detalle (etapa 4): que se comparte y que vive en cada instancia')
db=d4.box('<b>Estado compartido</b>\nPostgreSQL: carrito con version,\npedidos, Idempotency-Key\nRedis: cache de catalogo',1180,250,260,110,'db')
cl=d4.box('<b>Cliente</b>\nAuthorization: Bearer',40,250,200,80,'front')
lb=d4.box('<b>nginx</b>\nupstream api (zone)\nmax_fails=3 · fail_timeout=10s\nproxy_next_upstream\n(no reintenta POST)',320,220,240,140,'infra')
for i,y in ((1,100),(2,360)):
    g=d4.box(f'api-{i}',660,y,420,200,'group',True)
    d4.box('<b>JwtSecurityConfig</b>\nSTATELESS: sin sesion',680,y+45,180,60,'api')
    d4.box('<b>Casos de uso</b>\nmodulos del monolito',880,y+45,180,60,'app')
    d4.box('<b>Probes y apagado</b>\nreadiness · graceful',680,y+125,180,55,'infra')
    d4.box('<b>Pool Hikari</b>\n10 conexiones',880,y+125,180,55,'infra')
    d4.link(lb,g,'',exit=f'exitX=1;exitY={0.25 if i==1 else 0.75};entryX=0;entryY=0.5;')
    d4.link(g,db,'',exit=f'exitX=1;exitY=0.5;entryX=0;entryY={0.3 if i==1 else 0.7};')
d4.link(cl,lb,'',exit='exitX=1;exitY=0.5;entryX=0;entryY=0.5;')

# Cada pagina lleva su nota "Como leer" para quien no conoce las piezas; sin ella el script falla.
NGINX='nginx: balanceador de carga. Recibe cada peticion y la envia a una u otra instancia segun lo configurado (LB=): por turnos, menos conexiones, IP, token o peso.'
LOCAL='Probado solo en local con docker compose; en Render corre una sola instancia. Las cifras de 1 CPU usan API_CPUS=1.0 (por defecto 0,5).'
K6='k6: herramienta de prueba que simula muchos usuarios a la vez (llamadas HTTP, sin navegador). No existe en produccion.'
HEXA='Capas (hexagonal): api recibe HTTP; application coordina cada caso de uso; los puertos (port.in / port.out) son interfaces; infrastructure habla con la base y otras tecnologias.'
SOLIDA='Flecha llena: llama o envia datos. Flecha punteada: implementa una interfaz o protege.'

v1.guia('Un unico programa genera las paginas y guarda los datos. Todo se despliega junto.',
        'Thymeleaf arma el HTML en el servidor; htmx actualiza partes de la pagina sin recargarla. Flyway crea y actualiza las tablas.',
        'Limite de esta etapa: la pantalla esta pegada al backend.')
v2.guia('Tres capas: el front (Angular, archivos estaticos), la API (reglas de negocio) y la base de datos. Cada una se despliega por separado.',
        'rewrite /api/*: el sitio reenvia esas llamadas a la API, y el navegador ve una sola direccion.',
        'JWT: credencial firmada que viaja en cada llamada. ETag: evita pisar cambios ajenos. Idempotency-Key: reintentar no duplica el pedido.')
v.guia('Monolito modular: un solo programa dividido en modulos (identity, catalog, basket, ordering) que se hablan solo por interfaces.',
       'schema: carpeta de tablas dentro de la base, una por modulo. Cache (Redis): copia temporal del catalogo para no leer siempre la base.',
       'El recuadro de escalado se probo en local; en Render corre una sola instancia.')
v4.guia(K6, NGINX, 'Si una instancia deja de responder, nginx lo nota al fallar peticiones (no consulta la readiness).', LOCAL)
a.guia(HEXA, SOLIDA, 'En esta etapa las paginas salen del mismo proceso que el resto.')
b.guia(HEXA, SOLIDA, 'El navegador carga la SPA (Static Site) y esta llama a la API con un token JWT.')
m.guia(HEXA, SOLIDA, 'Cada recuadro de modulo repite esas capas. Entre modulos se llama solo por port.in. Redis es opcional: si cae, se lee de la base.')
d4.guia(K6+' En este detalle es el Cliente.', NGINX,
        'Sin sesion (STATELESS): ninguna instancia recuerda al usuario, por eso cualquiera atiende. Hikari: conexiones a la base que reutiliza cada instancia.',
        'Probes: avisan si la app esta lista (nginx no las consulta). Graceful: termina lo que esta haciendo antes de apagarse.', LOCAL)

out=pathlib.Path(sys.argv[1])
out.write_text('<mxfile>'+''.join(p.xml(i) for i,p in enumerate([v1,v2,v,v4,a,b,m,d4]))+'</mxfile>',encoding='utf-8')
