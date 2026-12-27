# StockFlow API

[![CI](https://github.com/KelvinFV/stockflow-api/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/KelvinFV/stockflow-api/actions/workflows/ci.yml)
[![Java 25](https://img.shields.io/badge/Java-25-orange)](pom.xml)
[![Spring Boot 4.2](https://img.shields.io/badge/Spring%20Boot-4.2-6DB33F)](pom.xml)
[![Licença MIT](https://img.shields.io/badge/licen%C3%A7a-MIT-blue)](LICENSE)

API REST de estoque e pedidos para pequenos negócios, feita com Java, Spring Boot e PostgreSQL. Inclui autenticação JWT, controle de concorrência no estoque, documentação Swagger e um painel web simples.

**Sumário:** [Problema](#o-problema) · [Capturas de tela](#capturas-de-tela) · [Arquitetura](#arquitetura) · [Regras de negócio](#regras-de-negócio) · [Como rodar](#como-rodar-localmente) · [Testes](#testes) · [Endpoints](#endpoints) · [Limitações](#limitações)

## O problema

Quando um pequeno negócio controla estoque e pedidos em planilhas, é fácil vender o que não existe, perder o histórico de entradas e saídas ou devolver a quantidade errada ao cancelar uma venda.

O StockFlow trata esses casos no servidor:

- dois pedidos simultâneos não conseguem vender a mesma unidade;
- pedido, saldo e histórico mudam juntos ou não mudam;
- toda alteração de saldo gera uma movimentação que explica sua origem;
- cada pessoa acessa apenas o que seu papel permite.

## Capturas de tela

<!--
  Para cada imagem: salve o arquivo em docs/imagens/ com o nome indicado,
  apague a linha "Espaço reservado" e remova os marcadores de comentário da linha da imagem.
  Não mostre tokens, senhas nem dados reais nas capturas.
-->

### Swagger: endpoints

> 📷 **Espaço reservado:** `docs/imagens/swagger-endpoints.png` (lista de endpoints no Swagger UI)

<!-- ![Lista de endpoints no Swagger UI](docs/imagens/swagger-endpoints.png) -->

### Swagger: confirmação de pedido

> 📷 **Espaço reservado:** `docs/imagens/swagger-confirmar-pedido.png` (resposta de `POST /api/v1/orders/{id}/confirm`)

<!-- ![Confirmação de pedido no Swagger UI](docs/imagens/swagger-confirmar-pedido.png) -->

### Painel: visão geral

> 📷 **Espaço reservado:** `docs/imagens/painel-visao-geral.png` (indicadores e produtos para reposição)

<!-- ![Visão geral do painel](docs/imagens/painel-visao-geral.png) -->

### Painel: pedidos

> 📷 **Espaço reservado:** `docs/imagens/painel-pedidos.png` (pedidos recentes com seus estados)

<!-- ![Lista de pedidos no painel](docs/imagens/painel-pedidos.png) -->

## Arquitetura

A aplicação é um **monólito modular**: um único processo Spring Boot, com o código separado por área de negócio. Assim, a confirmação de um pedido altera pedido e estoque na mesma transação de banco, sem coordenação entre serviços.

```mermaid
flowchart LR
    Cliente["Painel web / Swagger / cliente HTTP"] --> Security["Spring Security<br/>valida JWT e papel"]
    Security --> Controllers["Controllers<br/>HTTP e validação"]
    Controllers --> Services["Services<br/>regras e transações"]
    Services --> Repositories["Repositories<br/>Spring Data JPA"]
    Repositories --> DB[("PostgreSQL")]
    Flyway["Flyway<br/>migrações"] --> DB
```

| Pacote | Responsabilidade |
| --- | --- |
| `catalog` | Categorias e produtos |
| `partner` | Clientes e fornecedores |
| `inventory` | Saldos, movimentações e relatório de estoque baixo |
| `order` | Pedidos, transições de estado e resumo por período |
| `security` | Login, JWT, usuários e papéis |
| `shared` | Erros padronizados, paginação e configuração OpenAPI |

**Tecnologias:** Java 25, Spring Boot 4.2 (Web MVC, Data JPA, Validation, Security, Actuator), PostgreSQL 17, Flyway, springdoc-openapi, JUnit, Mockito, Docker Compose e GitHub Actions.

O schema é criado somente pelas migrações Flyway; o Hibernate apenas o valida. Os motivos das principais escolhas estão em [decisões técnicas](docs/decisoes-tecnicas.md), e as entidades, no [modelo de dados](docs/modelo-dados-v1.md).

## Regras de negócio

### Autenticação e papéis

O login devolve um token JWT assinado com HS256, válido por 15 minutos por padrão. A cada requisição protegida, a API confere assinatura, emissor e validade, e lê o papel no próprio token. As senhas são guardadas como hash BCrypt.

| Ação | ADMIN | OPERATOR |
| --- | :---: | :---: |
| Consultar dados e relatórios | ✅ | ✅ |
| Registrar entradas e saídas de estoque | ✅ | ✅ |
| Criar, confirmar e cancelar pedidos | ✅ | ✅ |
| Criar, editar e desativar cadastros | ✅ | ❌ |
| Criar usuários | ✅ | ❌ |

Sem um token válido, a resposta é `401`. Com um token válido, mas sem permissão, é `403`.

### Pedidos e estoque

```mermaid
stateDiagram-v2
    [*] --> PENDING: criar
    PENDING --> CONFIRMED: confirmar (baixa o estoque)
    PENDING --> CANCELLED: cancelar (não altera o estoque)
    CONFIRMED --> CANCELLED: cancelar (devolve o estoque)
    CANCELLED --> [*]
```

- **Criação:** exige cliente e produtos ativos e saldo suficiente. O preço é copiado para o item, e o total é calculado no servidor. Um pedido pendente **não reserva** estoque.
- **Confirmação:** confere o saldo de novo. Se faltar estoque para um item, nenhum item é baixado.
- **Cancelamento:** se o pedido já estava confirmado, devolve as quantidades ao saldo.
- **Transição inválida:** confirmar ou cancelar duas vezes resulta em `409 Conflict`, sem repetir a baixa ou a devolução.

### Como a consistência é garantida

A confirmação acontece em uma única transação (`@Transactional`):

1. bloqueia o pedido (`PESSIMISTIC_WRITE`) e verifica se está pendente;
2. bloqueia os produtos, sempre na mesma ordem, para reduzir o risco de deadlock;
3. confere o saldo de todos os itens;
4. baixa os saldos, grava as movimentações `SALE` e muda o estado do pedido.

Se qualquer etapa falhar, tudo é desfeito. As entradas e saídas manuais bloqueiam o mesmo produto e, por isso, não competem com os pedidos. Como última proteção, o banco rejeita saldo negativo com uma restrição `CHECK (quantity >= 0)`.

O código está em [`CustomerOrderService`](src/main/java/com/stockflow/order/CustomerOrderService.java) e [`InventoryService`](src/main/java/com/stockflow/inventory/InventoryService.java).

## Como rodar localmente

**Pré-requisitos:** JDK 25 ou superior e Docker com Compose. O Maven é baixado pelo Maven Wrapper.

### 1. Clone o projeto e crie o `.env`

```powershell
git clone https://github.com/KelvinFV/stockflow-api.git
cd stockflow-api
Copy-Item .env.example .env
```

No Linux ou macOS, use `cp .env.example .env`.

### 2. Preencha o `.env`

| Variável | Valor |
| --- | --- |
| `JWT_SECRET_BASE64` | Chave aleatória de pelo menos 32 bytes, em Base64 |
| `JWT_TTL_SECONDS` | Validade do token em segundos (padrão: `900`) |
| `BOOTSTRAP_ADMIN_EMAIL` | E-mail do primeiro administrador |
| `BOOTSTRAP_ADMIN_PASSWORD` | Senha do primeiro administrador; use pelo menos 12 caracteres |

Para gerar a chave no PowerShell:

```powershell
$bytes = New-Object byte[] 32
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes)
[Convert]::ToBase64String($bytes)
```

No Linux ou macOS: `openssl rand -base64 32`.

O administrador é criado na primeira inicialização. O `.env` é ignorado pelo Git.

### 3. Inicie o banco e a API

```powershell
docker compose up -d --wait db
.\mvnw.cmd spring-boot:run
```

No Linux ou macOS, troque o segundo comando por `sh ./mvnw spring-boot:run`.

| Recurso | Endereço |
| --- | --- |
| Painel web | <http://localhost:8080/> |
| Swagger UI | <http://localhost:8080/swagger-ui/api-docs.html> |
| Especificação OpenAPI | <http://localhost:8080/v3/api-docs> |
| Health check | <http://localhost:8080/actuator/health> |

### 4. Experimente no Swagger

1. Execute `POST /api/v1/auth/login` com o e-mail e a senha do `.env`.
2. Copie o `accessToken`, clique em **Authorize** e cole o valor.
3. Crie uma categoria, um produto e um cliente.
4. Registre uma entrada de estoque, crie um pedido e confirme-o.
5. Consulte o saldo e as movimentações do produto.

Para encerrar, use `Ctrl+C` na API e `docker compose down` no banco. Os dados ficam preservados no volume do Docker.

## Testes

Com o banco iniciado:

```powershell
.\mvnw.cmd verify
```

No Linux ou macOS: `sh ./mvnw verify`.

São 22 testes. Os de integração usam PostgreSQL real, em vez de um banco em memória, e cobrem:

- estoque insuficiente sem baixa parcial;
- rollback quando a gravação da movimentação falha;
- saídas simultâneas disputando as mesmas unidades;
- confirmações simultâneas do mesmo pedido;
- devolução de estoque no cancelamento.

O [workflow de CI](.github/workflows/ci.yml) executa a mesma suíte a cada push na `main` e em pull requests.

## Endpoints

Todas as rotas abaixo começam com `/api/v1`. Exceto o login, todas exigem `Authorization: Bearer <token>`.

| Área | Rotas |
| --- | --- |
| Autenticação | `POST /auth/login` |
| Usuários | `POST /users` |
| Categorias | `GET` e `POST /categories` · `GET` e `PUT /categories/{id}` · `PATCH /categories/{id}/deactivate` |
| Produtos | `GET` e `POST /products` · `GET` e `PUT /products/{id}` · `PATCH /products/{id}/deactivate` |
| Clientes | `GET` e `POST /customers` · `GET` e `PUT /customers/{id}` · `PATCH /customers/{id}/deactivate` |
| Fornecedores | `GET` e `POST /suppliers` · `GET` e `PUT /suppliers/{id}` · `PATCH /suppliers/{id}/deactivate` |
| Estoque | `GET /inventory/products/{productId}` · `GET .../movements` · `POST .../entries` · `POST .../exits` · `GET /inventory/low-stock` |
| Pedidos | `GET` e `POST /orders` · `GET /orders/{id}` · `POST /orders/{id}/confirm` · `POST /orders/{id}/cancel` · `GET /orders/summary?from=AAAA-MM-DD&to=AAAA-MM-DD` |

As listagens de produtos e pedidos são paginadas (`page`, `size`, `sort`). Produtos aceitam os filtros `name`, `categoryId` e `active`; pedidos aceitam `status`.

Exemplo de criação de pedido:

```http
POST /api/v1/orders
Authorization: Bearer <token>
Content-Type: application/json

{
  "customerId": "UUID-DO-CLIENTE",
  "items": [{ "productId": "UUID-DO-PRODUTO", "quantity": 2 }]
}
```

Se a quantidade passar do saldo, a resposta segue o formato de erro usado pela API:

```json
{
  "timestamp": "2026-12-27T15:03:08Z",
  "status": 409,
  "error": "Conflict",
  "message": "Estoque insuficiente para Chave inglesa. Disponível: 1 unidade(s).",
  "path": "/api/v1/orders",
  "details": {}
}
```

## Limitações

- Não há refresh token nem revogação imediata: um token emitido vale até expirar.
- As regras de acesso por papel ainda não têm testes automatizados.
- As quantidades são inteiras; não há venda por peso ou volume.
- A configuração incluída é para desenvolvimento local, não para produção.

## Licença

Distribuído sob a [licença MIT](LICENSE).
