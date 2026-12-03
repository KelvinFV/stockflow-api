# StockFlow — API de gestão de estoque e pedidos

> Projeto de portfólio em desenvolvimento incremental. O objetivo é construir, em etapas, uma API backend para pequenos negócios controlarem produtos, estoque e pedidos.

## Sobre o projeto

O StockFlow será uma API REST desenvolvida em Java para centralizar o cadastro de produtos, o registro de movimentações de estoque e o ciclo de vida de pedidos. O projeto servirá para demonstrar conhecimentos de backend, modelagem relacional, regras de negócio, transações, testes e documentação de APIs.

O projeto está sendo construído em incrementos. Funcionalidades previstas serão marcadas como concluídas somente depois de implementadas e verificadas.

## Estado atual

- Base Spring Boot inicializada com Java 25, Maven Wrapper e health check do Actuator.
- PostgreSQL local configurado em Docker Compose; as migrações Flyway são a fonte do schema.
- Catálogo de categorias e produtos implementado com validação, paginação, filtros e desativação lógica.
- Produtos possuem limite mínimo de estoque configurável; o painel lista produtos ativos no limite ou abaixo dele.
- Respostas de erro padronizadas para validação, conflitos e recursos ausentes.
- Há testes unitários para produtos e testes de integração das regras de estoque e pedidos. Os testes de integração exigem o PostgreSQL local.

## Endpoints implementados

| Método | Rota | Resultado |
| --- | --- | --- |
| POST | /api/v1/categories | Cria uma categoria. |
| GET | /api/v1/categories | Lista categorias. |
| GET | /api/v1/categories/{id} | Consulta uma categoria. |
| PUT | /api/v1/categories/{id} | Renomeia uma categoria. |
| PATCH | /api/v1/categories/{id}/deactivate | Desativa uma categoria sem removê-la. |
| POST | /api/v1/products | Cria um produto associado a uma categoria ativa. |
| GET | /api/v1/products | Pesquisa produtos com paginação e filtros opcionais. |
| GET | /api/v1/products/{id} | Consulta um produto. |
| PUT | /api/v1/products/{id} | Atualiza SKU, nome, descrição, preço, limite mínimo de estoque e categoria. |
| PATCH | /api/v1/products/{id}/deactivate | Desativa um produto sem removê-lo. |
| POST | /api/v1/customers | Cadastra um cliente. |
| GET | /api/v1/customers | Lista clientes. |
| GET | /api/v1/customers/{id} | Consulta um cliente. |
| PUT | /api/v1/customers/{id} | Atualiza os dados de um cliente. |
| PATCH | /api/v1/customers/{id}/deactivate | Desativa um cliente sem removê-lo. |
| POST | /api/v1/suppliers | Cadastra um fornecedor. |
| GET | /api/v1/suppliers | Lista fornecedores. |
| GET | /api/v1/suppliers/{id} | Consulta um fornecedor. |
| PUT | /api/v1/suppliers/{id} | Atualiza os dados de um fornecedor. |
| PATCH | /api/v1/suppliers/{id}/deactivate | Desativa um fornecedor sem removê-lo. |
| GET | /api/v1/inventory/products/{productId} | Consulta o saldo atual; produto sem movimentação começa com saldo zero. |
| GET | /api/v1/inventory/products/{productId}/movements | Lista o histórico de movimentações do produto. |
| POST | /api/v1/inventory/products/{productId}/entries | Registra uma entrada manual e, opcionalmente, o fornecedor. |
| POST | /api/v1/inventory/products/{productId}/exits | Registra uma saída manual se houver saldo suficiente. |
| GET | /api/v1/inventory/low-stock | Lista produtos ativos cujo saldo está no limite mínimo ou abaixo dele. |
| POST | /api/v1/orders | Cria um pedido pendente se cada quantidade couber no saldo disponível; itens recebem os preços atuais. |
| GET | /api/v1/orders | Lista pedidos com paginação e filtro opcional por estado (`PENDING`, `CONFIRMED` ou `CANCELLED`). |
| GET | /api/v1/orders/summary?from=AAAA-MM-DD&to=AAAA-MM-DD | Resume quantidade por estado e valor confirmado no período (datas inclusivas em horário de São Paulo). |
| GET | /api/v1/orders/{id} | Consulta pedido, itens, preços registrados e total calculado. |
| POST | /api/v1/orders/{id}/confirm | Confirma o pedido e baixa o estoque em uma transação. |
| POST | /api/v1/orders/{id}/cancel | Cancela o pedido; se já confirmado, devolve o estoque na mesma transação. |
| POST | /api/v1/auth/login | Valida e-mail e senha e retorna um token JWT Bearer. |
| POST | /api/v1/users | Cria uma conta ADMIN ou OPERATOR; somente ADMIN pode chamar. |
| GET | /actuator/health | Informa a saúde da aplicação e do banco. |

Todos os endpoints da API, exceto login e health check, exigem `Authorization: Bearer <token>`. ADMIN pode manter cadastros e criar contas. ADMIN e OPERATOR podem consultar dados, movimentar estoque e criar, confirmar ou cancelar pedidos. O token dura 15 minutos por padrão.

O login recebe `email` e `password` em `POST /api/v1/auth/login` e retorna `accessToken`, `tokenType`, `expiresInSeconds` e `role`. Envie o token nas chamadas protegidas no cabeçalho `Authorization: Bearer <accessToken>`. A interface guarda o token somente em memória durante a sessão da página; ao recarregar, é necessário entrar novamente.

## Documentação interativa da API

Com a aplicação em execução, acesse `http://localhost:8080/swagger-ui/api-docs.html` para explorar os endpoints, ver os formatos de entrada e resposta e usar **Try it out**. Primeiro chame `POST /api/v1/auth/login` com as credenciais configuradas e use **Authorize** com o token retornado. A especificação OpenAPI em JSON fica em `http://localhost:8080/v3/api-docs` e em YAML em `http://localhost:8080/v3/api-docs.yaml`. As chamadas feitas pelo Swagger alteram o banco local quando usam operações de criação, atualização ou movimentação.

Na pesquisa de produtos, os filtros aceitos são name, categoryId e active. A listagem de pedidos aceita `status`; por exemplo, `GET /api/v1/orders?status=PENDING`. A paginação usa page, size e sort.

Exemplo para criar uma categoria:

    POST /api/v1/categories
    Content-Type: application/json

    {"name":"Ferramentas"}

Exemplo para criar um produto:

    POST /api/v1/products
    Content-Type: application/json

    {
      "sku": "CHAVE-01",
      "name": "Chave inglesa",
      "description": "Aço",
      "unitPrice": 29.90,
      "minimumStock": 5,
      "categoryId": "UUID-DA-CATEGORIA"
    }

Exemplo para criar cliente ou fornecedor (e-mail e telefone são opcionais):

    POST /api/v1/customers
    Content-Type: application/json

    {"name":"Loja Central","email":"contato@example.com","phone":"+55 11 3333-4444"}

Exemplo de entrada de estoque; `supplierId` é opcional:

    POST /api/v1/inventory/products/UUID-DO-PRODUTO/entries
    Content-Type: application/json

    {"quantity":10,"supplierId":"UUID-DO-FORNECEDOR"}

Exemplo de saída manual:

    POST /api/v1/inventory/products/UUID-DO-PRODUTO/exits
    Content-Type: application/json

    {"quantity":2}

Exemplo para criar um pedido pendente; o total é calculado pela API usando os preços vigentes:

    POST /api/v1/orders
    Content-Type: application/json

    {
      "customerId": "UUID-DO-CLIENTE",
      "items": [
        {"productId": "UUID-DO-PRODUTO", "quantity": 2}
      ]
    }

Depois, use `POST /api/v1/orders/UUID-DO-PEDIDO/confirm` para confirmar ou `POST /api/v1/orders/UUID-DO-PEDIDO/cancel` para cancelar. A criação recusa quantidades acima do saldo atual. Pedidos pendentes não reservam estoque; por isso, a confirmação valida novamente e baixa todos os itens de uma só vez.

Exemplo de resumo de pedidos de um período (datas no fuso de São Paulo, incluindo os dois dias):

    GET /api/v1/orders/summary?from=2026-12-01&to=2026-12-31

O resultado informa o total de pedidos e a quantidade pendente, confirmada e cancelada. `confirmedRevenue` soma os itens apenas dos pedidos confirmados no intervalo.

## Interface visual

Com a API em execução, abra `http://localhost:8080/` no navegador. No bloco **Cadastros**, é possível criar clientes, fornecedores, categorias e produtos; o cadastro de produto associa uma categoria ativa e define seu estoque mínimo (inteiro maior ou igual a zero, padrão zero). O painel mostra o resumo de produtos, estoque e pedidos, destaca o saldo comparado ao mínimo e lista produtos ativos no limite ou abaixo dele. O bloco **Resumo de pedidos por período** permite escolher as datas e consulta total, status e valor confirmado. Também é possível registrar entradas e saídas, consultar o histórico, criar pedidos com vários produtos, confirmar pedidos pendentes e cancelar pedidos pendentes ou confirmados. No formulário do pedido, produtos sem estoque não são oferecidos, o saldo disponível aparece junto ao produto e a quantidade máxima pode ser pedida. A API também valida esse limite no servidor. A interface consome a mesma API e o mesmo banco usados pelos exemplos HTTP.

## Objetivos

- Construir uma API organizada em módulos de domínio, com responsabilidades claras.
- Proteger a consistência do estoque e dos pedidos por meio de regras de negócio e transações.
- Persistir os dados em banco relacional com migrações versionadas.
- Documentar e testar os principais fluxos da aplicação.
- Tornar o ambiente local reproduzível para que outras pessoas consigam executar o projeto.

## Escopo planejado

- Produtos e categorias: cadastro, consulta, atualização e desativação lógica.
- Clientes e fornecedores: cadastro e validação dos dados.
- Estoque: entradas e saídas registradas em um histórico de movimentações.
- Pedidos: criação com itens e total calculado pela API.
- Ciclo de pedidos: confirmação e cancelamento com atualização transacional do estoque.
- Consulta: paginação e filtros por nome, categoria, status e período.
- Relatórios: produtos no limite/abaixo do estoque mínimo e resumo de pedidos por período implementados.
- Segurança: autenticação JWT e autorização por papéis ADMIN e OPERATOR implementadas.

## Regras de negócio centrais

- O total de um pedido é calculado no servidor a partir dos itens e preços válidos.
- A criação recusa itens acima do saldo disponível; um pedido pendente não reserva unidades, e o saldo é conferido novamente ao confirmar.
- Um pedido não pode ser confirmado se não houver estoque suficiente.
- A confirmação do pedido e a baixa de estoque devem ocorrer na mesma transação.
- Uma falha durante uma operação transacional não pode deixar pedido e estoque em estados inconsistentes.
- As movimentações de estoque são mantidas como histórico; não são editadas para apagar o rastro de alterações.
- Produtos desativados deixam de ser oferecidos para novos pedidos, sem perder o histórico existente.

## Tecnologias propostas

A base inicial usa Java 25 (LTS) e Spring Boot 4.2.0. As versões e ajustes posteriores serão registrados no pom.xml e nos documentos de decisão.

- Java 25 (LTS)
- Spring Boot 4.2.0, Spring Web MVC, Spring Data JPA e Bean Validation
- Spring Security com JWT Bearer, BCrypt e papéis ADMIN/OPERATOR
- PostgreSQL e Flyway
- OpenAPI/Swagger para documentação dos endpoints
- JUnit e ferramentas de teste do ecossistema Spring
- Docker e Docker Compose para execução local

O segredo de assinatura JWT e as credenciais do primeiro administrador são carregados de variáveis de ambiente ou de `.env`, que não é versionado. Senhas são persistidas somente como hashes BCrypt.

## Organização proposta

A aplicação será um monólito modular, organizado por funcionalidade. A estrutura final poderá ser ajustada durante a modelagem, mantendo as dependências e responsabilidades explícitas.

    src/main/java/com/stockflow/
      shared/       # erros e respostas comuns
      catalog/
        category/   # categorias
        product/    # produtos
      partner/      # clientes e fornecedores
      inventory/    # saldos e movimentações de estoque
      order/        # pedidos e transições de estado
      security/     # autenticação JWT, usuários e autorização por papéis
    src/main/resources/
      db/migration/ # migrações Flyway
      static/       # painel web servido pelo Spring Boot
    src/test/java/  # testes unitários e de integração
    docs/           # decisões técnicas e documentação complementar

Dentro de cada módulo, a separação entre domínio, casos de uso, persistência e camada HTTP será aplicada onde ajudar a manter as regras claras, sem criar camadas sem necessidade.

## Etapas de implementação

- [x] **1. Planejamento e modelagem** — requisitos, casos de uso e modelo inicial registrados em docs/modelo-dados-v1.md.
- [x] **2. Fundação da aplicação** — versões compatíveis, projeto Spring Boot, PostgreSQL, Flyway, validação, tratamento uniforme de erros e documentação OpenAPI/Swagger.
- [x] **3. Cadastros básicos** — categorias, produtos, clientes e fornecedores com validação e persistência; cobertura automatizada será ampliada nas próximas revisões.
- [x] **4. Controle de estoque** — entradas e saídas manuais, saldo não negativo, histórico, associação opcional ao fornecedor e testes de limites, rollback transacional e concorrência.
- [x] **5. Pedidos e transações** — criação com preço calculado pela API, confirmação e cancelamento transacionais; testes cobrem estoque insuficiente, transições repetidas, rollback e confirmação concorrente.
- [x] **6. Consulta e relatórios** — paginação e filtros de catálogo e pedidos, relatório de estoque baixo e resumo de pedidos por período implementados.
- [x] **7. Autenticação e autorização** — login JWT, senhas BCrypt, bootstrap configurável do primeiro ADMIN e papéis ADMIN/OPERATOR; segredos ficam fora do repositório.
- [x] **8. Execução reproduzível e documentação** — Docker Compose, configuração local, instruções para iniciar/parar, testes, Swagger e limitações documentados.
- [ ] **9. Revisão para publicação** — executar verificações automatizadas, revisar segurança e documentação e publicar apenas funcionalidades realmente entregues.

## Critérios de conclusão

O projeto estará pronto para apresentação quando:

- Os endpoints tiverem contratos, validações e códigos HTTP documentados.
- As regras críticas tiverem testes, incluindo indisponibilidade de estoque e rollback transacional.
- API e PostgreSQL puderem ser iniciados localmente seguindo as instruções do README.
- Testes e build passarem em ambiente limpo.
- Não houver credenciais, tokens ou dados pessoais reais no repositório ou nos logs.
- As limitações e funcionalidades ainda pendentes estiverem descritas com honestidade.

## Execução local

Requisitos

- JDK 25 (LTS), usado para compilar o projeto com a versão definida no pom.xml.
- Docker com Compose.
- Arquivo `.env` local com chave JWT e credenciais do primeiro administrador.
- Postman é opcional; os exemplos também podem ser enviados com qualquer cliente HTTP.

Configure os valores locais sem gravar segredos no repositório:

    Copy-Item .env.example .env

Gere uma chave Base64 aleatória de 32 bytes no PowerShell:

    $keyBytes = New-Object byte[] 32
    $random = [Security.Cryptography.RandomNumberGenerator]::Create()
    $random.GetBytes($keyBytes)
    [Convert]::ToBase64String($keyBytes)
    $random.Dispose()

Cole o resultado em `JWT_SECRET_BASE64` no `.env`, substitua o e-mail de exemplo e defina uma senha única com pelo menos 12 caracteres em `BOOTSTRAP_ADMIN_PASSWORD`. O `.env` está no `.gitignore`. No primeiro início, a API cria essa conta como ADMIN; essa inicialização não redefine uma conta já existente.

Suba o PostgreSQL local:

    docker compose up -d db

Confira se o container está saudável:

    docker compose ps

Inicie a API pelo Maven Wrapper no terminal do PowerShell:

    cmd.exe /d /c mvnw.cmd spring-boot:run

Verifique a saúde da aplicação:

    Invoke-RestMethod http://localhost:8080/actuator/health

O resultado esperado contém `"status": "UP"`. Para executar os testes automatizados, mantenha o PostgreSQL iniciado e rode em outro terminal:

    cmd.exe /d /c mvnw.cmd test

As credenciais do Compose e de application.properties são apenas para desenvolvimento local; não as reutilize em ambientes compartilhados ou de produção.

Depois de iniciar a API, entre em `http://localhost:8080/` com a conta ADMIN configurada. Para criar uma conta OPERATOR, use o Swagger autenticado em **Authorize** e envie `POST /api/v1/users` com `email`, `password` e `role` (`OPERATOR` ou `ADMIN`).

Para encerrar a aplicação, use `Ctrl+C` no terminal onde o Maven está rodando. Para parar o banco sem apagar os dados locais:

    docker compose down

O Docker Desktop precisa estar aberto para os comandos do Compose. Se aparecer erro de conexão com o Docker Engine, inicie o Docker Desktop e aguarde o estado ficar pronto antes de repetir `docker compose up -d db`.

Para confirmar que o arquivo local não será enviado ao Git:

    git check-ignore -v .env

Esse comando deve apontar a regra `.env` do `.gitignore`. O arquivo `.env.example` contém somente campos vazios para servir de modelo.

## Documentação do projeto

As principais decisões técnicas e seus efeitos estão registradas em [docs/decisoes-tecnicas.md](docs/decisoes-tecnicas.md), e o modelo do domínio em [docs/modelo-dados-v1.md](docs/modelo-dados-v1.md). A documentação OpenAPI é gerada a partir dos controllers, contratos e anotações do código; o Swagger UI fica disponível em `/swagger-ui/api-docs.html`.

## Status

**Catálogos, cadastros básicos, painel visual, estoque, pedidos, relatórios e autenticação implementados.** A etapa de execução local e documentação está concluída. A revisão final permanece pendente: a compilação foi concluída, mas a suíte não pôde ser confirmada neste ambiente sem acesso ao Docker Engine/PostgreSQL e com o JDK 26 instalado no lugar do JDK 25 documentado.
