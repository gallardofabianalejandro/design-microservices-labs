import html, pathlib, sys
FILL={'front':('#d5e8d4','#82b366'),'api':('#dae8fc','#6c8ebf'),'app':('#fff2cc','#d6b656'),'port':('#ffffff','#666666'),'infra':('#e1d5e7','#9673a6'),'db':('#f5f5f5','#666666'),'ext':('#ffe6cc','#d79b00'),'group':('#fbfbfb','#999999')}
class Page:
    def __init__(s,name): s.name=name; s.c=[]; s.n=0
    def _id(s): s.n+=1; return f'n{s.n}'
    def box(s,text,x,y,w,h,kind,group=False,shape=''):
        i=s._id(); f,k=FILL[kind]
        st=f'rounded=1;arcSize=6;whiteSpace=wrap;html=1;fillColor={f};strokeColor={k};fontSize=12;'
        if group: st+='verticalAlign=top;align=left;spacingLeft=14;spacingTop=4;fontStyle=1;fontSize=13;'
        if shape=='db': st=f'shape=cylinder3;whiteSpace=wrap;html=1;size=12;fillColor={f};strokeColor={k};fontSize=12;'
        s.c.append(f'<mxCell id="{i}" value="{html.escape(text.replace(chr(10),"<br>"))}" style="{st}" vertex="1" parent="1"><mxGeometry x="{x}" y="{y}" width="{w}" height="{h}" as="geometry"/></mxCell>')
        return i
    def title(s,text): s.c.append(f'<mxCell id="{s._id()}" value="{html.escape(text)}" style="text;html=1;fontSize=20;fontStyle=1;" vertex="1" parent="1"><mxGeometry x="20" y="10" width="900" height="30" as="geometry"/></mxCell>')
    def link(s,a,b,label='',dashed=False,exit=None):
        st='endArrow=block;endFill=1;html=1;rounded=1;edgeStyle=orthogonalEdgeStyle;fontSize=11;labelBackgroundColor=#ffffff;'+('dashed=1;' if dashed else '')+(exit or '')
        s.c.append(f'<mxCell id="{s._id()}" value="{html.escape(label)}" style="{st}" edge="1" parent="1" source="{a}" target="{b}"><mxGeometry relative="1" as="geometry"/></mxCell>')
    def xml(s,i): return f'<diagram id="p{i}" name="{html.escape(s.name)}"><mxGraphModel grid="1" gridSize="10" page="0"><root><mxCell id="0"/><mxCell id="1" parent="0"/>{"".join(s.c)}</root></mxGraphModel></diagram>'

down='exitX=0.5;exitY=1;entryX=0.5;entryY=0;'
# Etapa 1
a=Page('1 Monolito'); a.title('Etapa 1 - Monolito con paginas del servidor (commit e201fe1)')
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
b=Page('2 Tres capas'); b.title('Etapa 2 - SPA + API REST + PostgreSQL (commit d8f5089)')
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
m=Page('3 Monolito modular'); m.title('Etapa 3 - Monolito modular + cache Redis')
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

out=pathlib.Path(sys.argv[1])
out.write_text('<mxfile>'+''.join(p.xml(i) for i,p in enumerate([a,b,m]))+'</mxfile>',encoding='utf-8')
