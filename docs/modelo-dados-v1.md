# Modelo de dados inicial — StockFlow

**Status:** decisões de domínio aprovadas pelo usuário; implementação incremental
**Escopo:** primeira versão da API de catálogo, estoque e pedidos

## Decisões de domínio

### Categoria

Representa um agrupamento de produtos.

- Identificador UUID.
- Nome obrigatório e único, sem diferenciar maiúsculas de minúsculas.
- Estado ativo/inativo.
- Uma categoria pode ter vários produtos.
- Categorias e produtos não são apagados fisicamente quando já possuem histórico relacionado.

### Produto

Representa um item que pode ser vendido.

- Identificador UUID.
- SKU obrigatório, normalizado para maiúsculas e único.
- Nome obrigatório, descrição opcional.
- Categoria obrigatória.
- Preço unitário positivo, com duas casas decimais.
- Limite mínimo de estoque inteiro e não negativo, padrão zero. Produtos ativos com saldo igual ou inferior ao limite aparecem no relatório de reposição; produto sem saldo persistido é tratado como saldo zero.
- Estado ativo/inativo.
- Datas de criação e atualização.
- Não armazena quantidade em estoque: essa informação pertence ao módulo de inventário.

Desativar um produto impede que ele seja incluído em novos pedidos, mas preserva sua associação a pedidos e movimentações antigas.

### Saldo e movimentação de estoque

O saldo atual e seu histórico serão persistidos separadamente do produto.

**Saldo de estoque**

- Um saldo por produto.
- Quantidade inteira igual ou maior que zero.
- A operação bloqueia a linha do produto durante uma alteração de saldo; esse bloqueio serializa a criação do primeiro saldo e as alterações posteriores para o mesmo produto.

**Movimentação**

- Identificador UUID, produto, tipo, quantidade positiva e data/hora.
- Tipos iniciais: entrada manual, saída manual, venda por pedido e devolução por cancelamento.
- Registros são imutáveis; correções são feitas por uma nova movimentação.
- Cada alteração de saldo e sua movimentação correspondente acontecem na mesma transação.

A primeira entrada de estoque também será uma movimentação. Assim, o histórico explica como o saldo atual foi formado. O saldo começa em zero e só é persistido na primeira entrada ou saída válida. Entradas manuais podem apontar para um fornecedor ativo; saídas manuais não têm fornecedor.

### Pedido e item do pedido

**Pedido**

- Identificador UUID, cliente, estado, datas de criação e atualização.
- Estados iniciais: pendente, confirmado e cancelado.
- Criar o pedido valida que cada quantidade não exceda o saldo atual, mas não reserva estoque; a disponibilidade é conferida novamente na confirmação.
- O total é calculado no servidor a partir dos itens, nunca aceito do cliente.
- Confirmar um pedido baixa todo o estoque em uma única transação.
- Cancelar um pedido confirmado devolve as quantidades ao saldo e registra movimentações de devolução.
- Cancelar um pedido pendente não altera o estoque.
- Uma operação repetida ou uma transição de estado inválida não pode duplicar baixas ou devoluções.

Os produtos de um pedido são bloqueados em ordem consistente durante criação, confirmação ou devolução para evitar disputa com movimentações de estoque. O próprio pedido também é bloqueado durante a transição, impedindo confirmações ou cancelamentos concorrentes duplicados. A confirmação exige que todos os itens tenham saldo; nenhum item é baixado parcialmente.

As movimentações de venda e devolução guardam o identificador do pedido que as originou. O preço e a quantidade de cada item ficam registrados no pedido, preservando o histórico mesmo que o cadastro do produto seja atualizado depois.

**Item do pedido**

- Identificador, pedido, produto, quantidade inteira positiva e preço unitário no momento da criação.
- O preço é uma cópia do preço vigente quando o item é adicionado; mudanças futuras no cadastro não alteram pedidos existentes.
- O total do item é quantidade multiplicada pelo preço registrado no item.

### Cliente e fornecedor

Cliente e fornecedor terão identificadores UUID, nome obrigatório, e-mail e telefone opcionais (validados quando informados), estado ativo/inativo e datas de criação e atualização. Compartilham a tabela `partners`, diferenciados pelo tipo `CUSTOMER` ou `SUPPLIER`, e são expostos em rotas próprias. O cadastro será implementado antes dos pedidos; a entrada manual de estoque poderá registrar um fornecedor quando essa associação estiver disponível.

### Usuário e autenticação

- Conta com UUID, e-mail único sem diferenciar maiúsculas/minúsculas, hash BCrypt da senha, papel `ADMIN` ou `OPERATOR`, estado ativo e data de criação.
- O primeiro ADMIN é criado de forma idempotente a partir de `BOOTSTRAP_ADMIN_EMAIL` e `BOOTSTRAP_ADMIN_PASSWORD`; esses valores não são guardados no código.
- O login emite um JWT Bearer assinado com HMAC-SHA256, com emissor, instante de expiração e papel. O segredo Base64 vem de `JWT_SECRET_BASE64` e deve ter pelo menos 32 bytes aleatórios após decodificação.
- A API valida assinatura, emissor e expiração em cada requisição protegida. O token expira em 15 minutos por padrão; não há refresh token nem revogação imediata, então mudanças de papel e desativação de conta passam a valer para tokens emitidos anteriormente quando expirarem.
- ADMIN administra cadastros e cria contas. ADMIN e OPERATOR consultam dados, registram movimentações e gerenciam o ciclo de pedidos.

## Relacionamentos

- Categoria 1:N Produto.
- Produto 1:1 Saldo de estoque.
- Produto 1:N Movimentação de estoque.
- Cliente 1:N Pedido.
- Pedido 1:N Item do pedido.
- Produto 1:N Item do pedido.

Produtos referenciados por movimentações ou pedidos serão desativados em vez de removidos.

## Casos de uso da primeira entrega funcional

1. Criar e consultar categorias.
2. Criar, consultar, editar e desativar produtos.
3. Validar SKU único, preço positivo, nome e categoria ativa.
4. Pesquisar produtos com paginação e filtros básicos.

O primeiro incremento de código será o catálogo de categorias e produtos. Estoque e pedidos serão adicionados em incrementos posteriores, depois de estabilizar o catálogo.

## Riscos e controles

- **Venda acima do saldo por concorrência:** bloquear os saldos dos produtos em ordem consistente durante a confirmação.
- **Pedido com preço alterado após a venda:** gravar o preço unitário no item do pedido.
- **Histórico inconsistente:** persistir saldo, pedido e movimentações na mesma transação.
- **Dados pessoais em logs:** não registrar corpos de requisição nem contatos de clientes em logs.
- **Identificadores reutilizados por erro:** usar UUID e restrições únicas no banco.

## Ponto que exige confirmação de produto

O modelo assume itens contáveis em unidades inteiras e preços com duas casas decimais. Se o domínio precisar vender produtos fracionados (por peso, volume ou comprimento), a quantidade deverá usar precisão decimal antes da implementação do inventário.
