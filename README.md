# StockFlow — API de gestão de estoque e pedidos

> Projeto de portfólio em desenvolvimento incremental. O objetivo é construir, em etapas, uma API backend para pequenos negócios controlarem produtos, estoque e pedidos.

## Sobre o projeto

O StockFlow será uma API REST desenvolvida em Java para centralizar o cadastro de produtos, o registro de movimentações de estoque e o ciclo de vida de pedidos. O projeto servirá para demonstrar conhecimentos de backend, modelagem relacional, regras de negócio, transações, testes e documentação de APIs.

O projeto está sendo construído em incrementos. Funcionalidades previstas serão marcadas como concluídas somente depois de implementadas e verificadas.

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
- Relatórios: produtos abaixo do limite de estoque e resumo de pedidos por período.
- Segurança: autenticação e autorização por papéis ADMIN e OPERATOR, adicionadas depois que o núcleo funcional estiver estável.

## Regras de negócio centrais

- O total de um pedido é calculado no servidor a partir dos itens e preços válidos.
- Um pedido não pode ser confirmado se não houver estoque suficiente.
- A confirmação do pedido e a baixa de estoque devem ocorrer na mesma transação.
- Uma falha durante uma operação transacional não pode deixar pedido e estoque em estados inconsistentes.
- As movimentações de estoque são mantidas como histórico; não são editadas para apagar o rastro de alterações.
- Produtos desativados deixam de ser oferecidos para novos pedidos, sem perder o histórico existente.

## Tecnologias propostas

A base inicial usa Java 25 (LTS) e Spring Boot 4.2.0. As versões e ajustes posteriores serão registrados no pom.xml e nos documentos de decisão.

- Java 25 (LTS)
- Spring Boot 4.2.0, Spring Web MVC, Spring Data JPA e Bean Validation
- PostgreSQL e Flyway
- OpenAPI/Swagger para documentação dos endpoints
- JUnit e ferramentas de teste do ecossistema Spring
- Docker e Docker Compose para execução local

A autenticação com Spring Security faz parte do plano, mas será implementada após os fluxos essenciais de produtos, estoque e pedidos.

## Organização proposta

A aplicação será um monólito modular, organizado por funcionalidade. A estrutura final poderá ser ajustada durante a modelagem, mantendo as dependências e responsabilidades explícitas.

    src/main/java/.../
      shared/       # erros e componentes comuns
      product/      # produtos e categorias
      customer/     # clientes e fornecedores
      inventory/    # movimentações e regras de estoque
      order/        # pedidos e transições de estado
      security/     # autenticação e autorização, em etapa posterior
    src/main/resources/
      db/migration/ # migrações Flyway
    src/test/java/  # testes unitários e de integração
    docs/           # decisões técnicas e documentação complementar

Dentro de cada módulo, a separação entre domínio, casos de uso, persistência e camada HTTP será aplicada onde ajudar a manter as regras claras, sem criar camadas sem necessidade.

## Etapas de implementação

- [ ] **1. Planejamento e modelagem** — revisar os requisitos, definir os casos de uso, desenhar entidades e relacionamentos, identificar invariantes e registrar decisões iniciais.
- [ ] **2. Fundação da aplicação** — escolher versões compatíveis, criar o projeto Spring Boot, configurar PostgreSQL, Flyway, validação, tratamento uniforme de erros e documentação OpenAPI.
- [ ] **3. Cadastros básicos** — implementar produtos, categorias, clientes e fornecedores com DTOs, validação, persistência e testes.
- [ ] **4. Controle de estoque** — implementar entradas e saídas, histórico de movimentações e testes para limites e dados inválidos.
- [ ] **5. Pedidos e transações** — criar pedidos e itens, calcular totais no servidor e implementar confirmação/cancelamento transacionais. Testar estoque insuficiente e rollback.
- [ ] **6. Consulta e relatórios** — adicionar paginação, filtros, produtos com estoque baixo e resumo de pedidos por período.
- [ ] **7. Autenticação e autorização** — proteger os endpoints no servidor e aplicar os papéis ADMIN e OPERATOR; manter segredos fora do código e dos logs.
- [ ] **8. Execução reproduzível e documentação** — preparar Docker Compose, exemplos de chamadas, instruções de configuração e execução, decisões arquiteturais e limitações conhecidas.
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

- JDK 25 ou mais recente compatível com Java 25.
- Docker com Compose.

Suba o PostgreSQL local:

    docker compose up -d db

Inicie a API pelo Maven Wrapper:

    .\mvnw.cmd spring-boot:run

Verifique a saúde da aplicação:

    Invoke-RestMethod http://localhost:8080/actuator/health

As credenciais do Compose e de application.yml são apenas para desenvolvimento local; não as reutilize em ambientes compartilhados ou de produção.

## Documentação do projeto

Decisões arquiteturais relevantes serão registradas em docs/ como ADRs curtos. A documentação da API será mantida junto ao código e disponibilizada via OpenAPI quando a aplicação estiver configurada.

## Status

**Fundação criada.** A aplicação Spring Boot 4.2.0 usa Java 25 e já inclui a configuração para PostgreSQL, Flyway, validação e health check. O modelo inicial do domínio está em docs/modelo-dados-v1.md. O próximo fluxo de negócio será o catálogo de produtos e categorias.
