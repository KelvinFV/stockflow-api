# Decisões técnicas — StockFlow

Este documento registra decisões que afetam a estrutura e a operação do projeto. O modelo de entidades e suas regras estão em [modelo-dados-v1.md](modelo-dados-v1.md).

## DT-001 — Monólito modular

**Estado:** adotada  
**Decisão:** manter uma aplicação Spring Boot única, organizada por módulos de domínio (`catalog`, `partner`, `inventory`, `order` e `security`).

**Motivo:** o escopo atual é um sistema pequeno, executado por uma única pessoa e implantado como uma API. Uma aplicação única reduz a configuração e permite que as transações de pedido e estoque atravessem os módulos sem coordenação distribuída.

**Efeito:** os módulos têm responsabilidades separadas no código, mas compartilham o mesmo processo, banco PostgreSQL e ciclo de implantação. Separar serviços só deve ser reavaliado se houver necessidade operacional concreta.

## DT-002 — PostgreSQL com Flyway como fonte do schema

**Estado:** adotada  
**Decisão:** persistir os dados no PostgreSQL e evoluir o schema por migrações Flyway versionadas. O Hibernate valida o schema (`ddl-auto=validate`) em vez de criá-lo ou alterá-lo automaticamente.

**Motivo:** as alterações de banco precisam ser revisáveis e reproduzíveis em diferentes ambientes.

**Efeito:** toda mudança de schema deve incluir uma nova migração em `src/main/resources/db/migration`; não se deve editar migrações já aplicadas em um ambiente compartilhado.

## DT-003 — Estoque e transições de pedido transacionais

**Estado:** adotada  
**Decisão:** atualizar saldo, registrar movimentação e alterar o estado do pedido na mesma transação. As operações bloqueiam as linhas necessárias durante a alteração.

**Motivo:** impedir saldo negativo e evitar que uma falha deixe o pedido, o saldo e o histórico em estados diferentes.

**Efeito:** pedido pendente não reserva saldo; a disponibilidade é validada ao criar e novamente ao confirmar. Cancelar um pedido confirmado devolve suas unidades e registra a devolução na mesma transação.

## DT-004 — JWT stateless e segredos locais fora do Git

**Estado:** adotada  
**Decisão:** usar Spring Security com token JWT Bearer HS256, validade curta configurável, senhas com BCrypt e papéis `ADMIN` e `OPERATOR`. A chave JWT e as credenciais de bootstrap são lidas de variáveis de ambiente ou do `.env` local, ignorado pelo Git.

**Motivo:** proteger a API sem manter sessão de servidor para a interface local e evitar credenciais dentro do código versionado.

**Efeito:** o token é enviado no cabeçalho `Authorization` e a interface o mantém somente em memória. O modelo `.env.example` não contém valores secretos. A configuração local é destinada a desenvolvimento; não é uma configuração de produção.
