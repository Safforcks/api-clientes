# API Clientes

**Cadastro de clientes por HTTP, persistência em PostgreSQL e integração com Angular.**

A `api-clientes` é uma API REST desenvolvida em Java com Spring Boot. Ela permite cadastrar, listar, consultar por ID, editar e desativar clientes. O acesso ao banco utiliza JDBC e SQL parametrizado.

A API integra o sistema de controle de clientes junto ao front-end [web-clientes](https://github.com/Safforcks/web-clientes), desenvolvido em Angular. A interface permite cadastrar, listar, editar e excluir clientes; o back-end recebe as requisições HTTP, executa as operações no PostgreSQL e devolve os resultados.

[Contrato HTTP](#contrato-http) · [Regras](#regras-e-comportamento-atual) · [Banco](#persistência-e-banco-de-dados) · [Execução](#executando-localmente) · [Angular](#consumindo-a-api-no-angular) · [Fontes](#fontes-e-referências)

## O projeto em imagens

Imagens já presentes no repositório:

<p align="center">
  <a href="https://github.com/user-attachments/assets/ed1416a2-ae69-47cb-948f-e0fb56f44a3e">
    <img src="https://github.com/user-attachments/assets/ed1416a2-ae69-47cb-948f-e0fb56f44a3e" alt="Visão do projeto API Clientes" width="100%" />
  </a>
</p>

<details>
<summary>Ver a segunda imagem do projeto</summary>

<p align="center">
  <a href="https://github.com/user-attachments/assets/1ff80df1-e2b5-45cc-a9c5-ae8d9cfdb604">
    <img src="https://github.com/user-attachments/assets/1ff80df1-e2b5-45cc-a9c5-ae8d9cfdb604" alt="Segunda imagem do projeto API Clientes" width="100%" />
  </a>
</p>

</details>

## Contrato HTTP

Com a configuração versionada, sem sobrescrita da porta por argumentos ou variáveis de ambiente, o endereço local esperado é:

```text
http://localhost:8080/api/v1/clientes
```

O arquivo `application.yaml` define apenas o nome da aplicação. A porta `8080` é o padrão do Spring Boot.

| Método | Rota | Entrada | Sucesso |
| --- | --- | --- | --- |
| `POST` | `/api/v1/clientes` | JSON com nome, e-mail, CPF e telefone. | `200 OK`, com mensagem de texto. |
| `GET` | `/api/v1/clientes` | Nenhum corpo ou parâmetro adicional. | `200 OK`, com array JSON de clientes ativos. |
| `GET` | `/api/v1/clientes/{id}` | UUID na URL. | `200 OK`, com o cliente ativo encontrado. |
| `PUT` | `/api/v1/clientes/{id}` | UUID na URL e JSON com os quatro campos. | `200 OK`, com mensagem de texto. |
| `DELETE` | `/api/v1/clientes/{id}` | UUID na URL. | `200 OK`, com mensagem de texto, após desativar o cliente. |

### JSON de cadastro e edição

```json
{
  "nome": "Cliente Exemplo",
  "email": "cliente@example.com",
  "cpf": "00000000000",
  "telefone": "21999990000"
}
```

Os dados são ilustrativos. O CPF acima não é válido e demonstra apenas o formato de armazenamento; a aplicação ainda não valida os dígitos verificadores.

O controller recebe um `Map<String, String>` e lê esses quatro campos. No cadastro, o ID é gerado no back-end com `UUID.randomUUID()`. Na edição, o ID utilizado é o da URL.

### JSON de consulta

Um cliente retornado possui este formato:

```json
{
  "id": "cbb1cf42-a098-4f13-8dc8-3371bc9a685c",
  "nome": "Cliente Exemplo",
  "email": "cliente@example.com",
  "cpf": "00000000000",
  "telefone": "21999990000"
}
```

A listagem retorna um array desses objetos. Se não houver clientes ativos, retorna `[]`.

Os campos `dataCadastro` e `ativo` existem na entidade, mas possuem `@JsonIgnore` e não são expostos no JSON. As consultas do repositório também não carregam esses dois campos.

### Mensagens e situações especiais

| Situação | Resposta implementada |
| --- | --- |
| Cadastro concluído | `200` — `Cliente cadastrado com sucesso.` |
| Edição concluída | `200` — `Cliente atualizado com sucesso.` |
| Exclusão lógica concluída | `200` — `Cliente excluido com sucesso` |
| Edição de ID inexistente ou inativo | `404` — `Cliente não encontrado para edição.` |
| Exclusão de ID inexistente ou já inativo | `404` — `Cliente não encontrado para exclusão.` |
| Consulta por ID inexistente ou inativo | `200`, sem objeto no corpo: o repositório retorna `null` e o controller usa `ResponseEntity.ok(cliente)`. |
| Exceção capturada pelo controller | `500`, com o texto de `e.getMessage()`. |

**A consulta por ID ainda não retorna 404 quando não encontra o cliente.** O consumidor deve tratar o corpo ausente, que o `HttpClient` pode representar como `null`.

Cadastro, edição e exclusão retornam texto, não um objeto JSON. O cadastro também não devolve o UUID criado nem um cabeçalho `Location` configurado pelo controller. Para obter os dados persistidos, consulte a listagem.

Erros de leitura do JSON ou conversão do UUID podem ser tratados pelo Spring antes de entrar no método do controller. Não existe um formato único de erro definido pela aplicação.

## Regras e comportamento atual

### Clientes ativos e exclusão lógica

Novos registros recebem `ativo = 1` pelo valor padrão da tabela. O `DELETE` não remove a linha: executa um `UPDATE` que altera `ativo` para `0`.

As operações seguem estas condições:

- A listagem e a consulta por ID retornam apenas registros com `ativo = 1`.
- A edição só altera um cliente ativo.
- A exclusão só desativa um cliente que ainda está ativo.
- O registro desativado continua disponível para conferência direta no banco.
- Não há endpoint de reativação.

A segunda exclusão do mesmo ID retorna 404, porque o registro já não atende à condição de cliente ativo.

### Campos e validações

| Dado | Regra efetivamente implementada |
| --- | --- |
| ID | UUID gerado no cadastro; usado como chave primária. |
| Nome | `VARCHAR(150) NOT NULL`, sem validação de texto vazio na aplicação. |
| E-mail | `VARCHAR(100) NOT NULL`, sem validação de formato ou unicidade. |
| CPF | `VARCHAR(11) NOT NULL`, sem validação de dígitos ou normalização de máscara. |
| Telefone | `VARCHAR(15) NOT NULL`, sem validação de formato ou normalização. |
| Duplicidade | Não há `UNIQUE` para e-mail ou CPF; valores repetidos são permitidos pelo esquema. |
| Edição | Atualiza nome, e-mail, CPF e telefone em conjunto; não é uma atualização parcial. |
| Consulta | Não possui filtros, paginação ou `ORDER BY`; não há ordem garantida na listagem. |
| Data de cadastro | Gerada pelo banco; não é alterada pelo SQL de edição. |

O limite de 11 caracteres do CPF não significa que o valor precise conter exatamente 11 dígitos: o esquema limita o comprimento, mas não valida o documento. Para os exemplos de consumo, envie CPF sem pontuação.

O `PUT` lê os quatro campos do corpo. Se um deles estiver ausente, seu valor será `null` e poderá violar `NOT NULL` no banco. Não utilize esse endpoint como se fosse um `PATCH`.

Não há DTOs de entrada, `@Valid`, validação de negócio ou tratamento específico de violação de restrição. Falhas de banco capturadas pelo controller retornam 500 com a mensagem recebida.

### CORS e acesso pelo navegador

[CorsConfiguration.java](src/main/java/br/com/software/api_clientes/config/CorsConfiguration.java) permite:

| Configuração | Valor atual |
| --- | --- |
| Origem | `http://localhost:4200` |
| Rotas | `/**` |
| Métodos | `POST`, `PUT`, `DELETE` e `GET` |
| Cabeçalhos | `*` |

A origem inclui protocolo, host e porta. `http://127.0.0.1:4200`, outra porta ou um domínio publicado são origens diferentes da configuração atual.

CORS controla o acesso entre origens no navegador. Não implementa autenticação: o projeto não possui configuração de login, token ou autorização por usuário.

## Arquitetura da aplicação

| Parte | Responsabilidade |
| --- | --- |
| [ApiClientesApplication](src/main/java/br/com/software/api_clientes/ApiClientesApplication.java) | Inicializa o Spring Boot. |
| [ClienteController](src/main/java/br/com/software/api_clientes/controllers/ClienteController.java) | Mapeia as rotas, monta a entidade e define as respostas HTTP. |
| [Cliente](src/main/java/br/com/software/api_clientes/entities/Cliente.java) | Representa os dados do cliente; utiliza Lombok `@Data` e Jackson `@JsonIgnore`. |
| [ClienteRepository](src/main/java/br/com/software/api_clientes/repositories/ClienteRepository.java) | Executa inserção, edição, exclusão lógica e consultas por JDBC. |
| [ConnectionFactory](src/main/java/br/com/software/api_clientes/factories/ConnectionFactory.java) | Abre conexões com `DriverManager` e centraliza a configuração JDBC. |
| [CorsConfiguration](src/main/java/br/com/software/api_clientes/config/CorsConfiguration.java) | Libera o consumo pelo front-end na origem configurada. |
| [schema.sql](src/main/resources/scripts/schema.sql) | Define a tabela e os valores padrão. |
| [application.yaml](src/main/resources/application.yaml) | Define o nome da aplicação. |

O fluxo é: o controller recebe a requisição, chama o repositório, o repositório abre uma conexão pela fábrica e executa o SQL. O resultado volta ao controller e é transformado em resposta HTTP.

Não há camada de serviço entre controller e repositório. O controller instancia o repositório diretamente, e o repositório instancia a fábrica. O projeto utiliza JDBC diretamente, sem JPA ou Hibernate.

Os comandos de escrita e a consulta por ID utilizam `PreparedStatement` com parâmetros. Cada operação abre sua própria conexão, gerenciada por `try-with-resources`.

## Persistência e banco de dados

### Configuração local

| Recurso | Configuração |
| --- | --- |
| PostgreSQL | Imagem `postgres:16`. |
| Banco | `bd-apiclientes`. |
| Usuário PostgreSQL | `software`. |
| Senha PostgreSQL | Consulte `POSTGRES_PASSWORD` no Compose e o valor correspondente em `ConnectionFactory.java`. |
| Conexão JDBC local | `jdbc:postgresql://localhost:5435/bd-apiclientes`. |
| Porta publicada PostgreSQL | `5435` na máquina, encaminhada para `5432` no container. |
| pgAdmin | [http://localhost:5052](http://localhost:5052). |
| Login pgAdmin | `admin@software.com`. |
| Senha pgAdmin | Consulte `PGADMIN_DEFAULT_PASSWORD` no Compose. |
| Servidor cadastrado dentro do pgAdmin | Host `postgres`, porta `5432`. |

A conexão Java está definida diretamente na fábrica. O código atual não lê as credenciais do banco de variáveis de ambiente nem de `spring.datasource`.

As variáveis do Compose configuram o container PostgreSQL; alterá-las não atualiza automaticamente a fábrica Java. Se o volume já foi inicializado, mudar essas variáveis também não redefine automaticamente usuários e senhas existentes.

### Tabela clientes

```sql
CREATE TABLE clientes (
    id           UUID PRIMARY KEY,
    nome         VARCHAR(150) NOT NULL,
    email        VARCHAR(100) NOT NULL,
    cpf          VARCHAR(11) NOT NULL,
    telefone     VARCHAR(15) NOT NULL,
    datacadastro TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    ativo        INT DEFAULT 1
);
```

| Coluna | Tipo Java | Observação |
| --- | --- | --- |
| `id` | `UUID` | Gerado pela aplicação. |
| `nome` | `String` | Nome do cliente. |
| `email` | `String` | E-mail sem validação específica. |
| `cpf` | `String` | Texto, preservando zeros à esquerda. |
| `telefone` | `String` | Texto. |
| `datacadastro` | `LocalDateTime dataCadastro` | Valor padrão gerado no banco; oculto no JSON. |
| `ativo` | `Integer` | `1` para ativo e `0` na exclusão lógica; oculto no JSON. |

O esquema não declara `NOT NULL` para `datacadastro` e `ativo`, nem `CHECK` restringindo o status a 0 ou 1. As operações implementadas usam os valores padrão e a condição `ativo = 1`.

Há uma única tabela, sem relacionamentos por chave estrangeira. O script não contém `IF NOT EXISTS`.

**A tabela deve ser criada manualmente.** O Compose cria o banco em um volume novo, mas não executa o script. O acesso JDBC implementado pela fábrica também não cria a tabela.

Para conferir inclusive os clientes desativados:

```sql
SELECT id, nome, email, cpf, telefone, datacadastro, ativo
FROM clientes
ORDER BY datacadastro DESC, id;
```

## Executando localmente

### Requisitos e tecnologias

O [pom.xml](pom.xml) declara Java 21, Spring Boot `4.1.2` e springdoc-openapi `3.2.0`. Inclui Spring Web MVC, PostgreSQL JDBC, Lombok, DevTools e suporte a testes Web MVC. As dependências sem versão explícita utilizam o gerenciamento do projeto pai.

Tenha JDK 21, Git e Docker com Compose. O repositório contém Maven Wrapper, portanto não exige Maven instalado separadamente.

```bash
git clone https://github.com/Safforcks/api-clientes.git
cd api-clientes
```

Execute os comandos seguintes na raiz do repositório. Na primeira preparação, é necessário acesso aos repositórios de dependências e ao registro de imagens.

### Subir o banco e o pgAdmin

```bash
docker compose up -d
docker compose ps
```

Aguarde os serviços ficarem saudáveis. O PostgreSQL usa `pg_isready` no health check; o pgAdmin verifica seu endpoint HTTP `/misc/ping` e depende de `service_healthy` do PostgreSQL.

Os volumes `postgres_data` e `pgadmin_data` preservam os dados. Os serviços compartilham a rede `clientes_network`, do tipo `bridge`, e utilizam a política `unless-stopped`.

O status saudável não confirma que a tabela `clientes` exista.

### Criar a tabela pelo pgAdmin

1. Abra [http://localhost:5052](http://localhost:5052).
2. Entre com o login e a senha configurados para o pgAdmin no Compose.
3. Registre um servidor com host `postgres`, porta `5432`, banco `bd-apiclientes` e usuário `software`.
4. Informe a senha PostgreSQL configurada no ambiente.
5. Abra o **Query Tool** no banco `bd-apiclientes` e execute [schema.sql](src/main/resources/scripts/schema.sql).

Em uma ferramenta instalada diretamente na máquina, use `localhost:5435`. O host `postgres:5432` é para comunicação dentro da rede Docker.

Como alternativa, abra o terminal interativo:

```bash
docker compose exec postgres psql -U software -d bd-apiclientes
```

Execute o `CREATE TABLE` completo desta documentação. Use `\d clientes` para conferir a tabela e `\q` para sair do `psql`.

### Iniciar o back-end

No Windows PowerShell:

```powershell
.\mvnw.cmd spring-boot:run
```

No Linux/macOS, o wrapper versionado pode precisar da permissão de execução:

```bash
chmod +x mvnw
./mvnw spring-boot:run
```

Pela IDE, importe como Maven, selecione o JDK 21 e execute `ApiClientesApplication`. Confira o suporte ao processamento de anotações do Lombok.

O Compose sobe somente PostgreSQL e pgAdmin; a API é executada separadamente.

### Documentação interativa

Com a aplicação iniciada, os endereços padrão esperados do springdoc são:

- [Swagger UI](http://localhost:8080/swagger-ui.html)
- [Documento OpenAPI em JSON](http://localhost:8080/v3/api-docs)

Esses endereços seguem o padrão da biblioteca declarada no projeto. Se não responderem, confira os logs, a porta e a configuração de Spring MVC, incluindo o uso de `@EnableWebMvc`.

### Testes e verificação manual

O repositório possui um teste `contextLoads()`, com `@SpringBootTest`, para carregar o contexto da aplicação. Ele não verifica o CRUD, as regras de exclusão lógica ou a persistência dos endpoints.

Para executar os testes:

```powershell
.\mvnw.cmd test
```

No Linux/macOS, utilize `./mvnw test`.

Roteiro manual: cadastre um cliente, liste para obter o ID, consulte por ID, edite os quatro campos, desative e liste novamente. Confira no banco que a linha permanece com `ativo = 0`. A consulta por ID desativado retorna 200 sem objeto, conforme a implementação atual.

## Exemplos de requisições

No Linux, macOS ou Git Bash:

```bash
# Listar clientes ativos
curl -i http://localhost:8080/api/v1/clientes

# Cadastrar um cliente de exemplo
curl -i -X POST http://localhost:8080/api/v1/clientes \
  -H 'Content-Type: application/json' \
  -d '{"nome":"Cliente Exemplo","email":"cliente@example.com","cpf":"00000000000","telefone":"21999990000"}'
```

Para uma consulta no PowerShell, use:

```powershell
Invoke-RestMethod -Uri "http://localhost:8080/api/v1/clientes"
```

Para consultar, editar ou excluir por ID, obtenha o UUID real na listagem e utilize a rota correspondente da tabela de endpoints.

## Consumindo a API no Angular

### Front-end desenvolvido: web-clientes

O [web-clientes](https://github.com/Safforcks/web-clientes) é a interface Angular desenvolvida para esta API. O projeto utiliza Angular 21, Bootstrap 5, formulários reativos, `HttpClient` e signals para apresentar e manter a lista de clientes.

A tela principal reúne uma tabela com nome, CPF, e-mail e telefone, um contador de clientes e ações para cadastro, edição e exclusão. Os formulários de cadastro e edição são apresentados em modais Bootstrap.

| Projeto | Responsabilidade | Endereço local |
| --- | --- | --- |
| [api-clientes](https://github.com/Safforcks/api-clientes) | Endpoints HTTP, acesso ao PostgreSQL e exclusão lógica. | `http://localhost:8080/api/v1/clientes` |
| [web-clientes](https://github.com/Safforcks/web-clientes) | Interface, formulários, validações de entrada e chamadas HTTP. | [http://localhost:4200](http://localhost:4200) |

O Angular não se conecta diretamente ao PostgreSQL. Todas as operações passam pela API.

### Como a interface utiliza os endpoints

As chamadas estão implementadas no componente `App`, em [src/app/app.ts](https://github.com/Safforcks/web-clientes/blob/main/src/app/app.ts).

| Ação na interface | Implementação no Angular | Requisição |
| --- | --- | --- |
| Abrir a tela ou recarregar a lista | `ngOnInit()` consulta a API e atualiza o signal `clientes`. | `GET /api/v1/clientes` |
| Realizar cadastro | `cadastrarCliente()` envia os campos de `formCadastro`, apresenta a mensagem, limpa o formulário e recarrega a lista. | `POST /api/v1/clientes` |
| Abrir a edição | `obterCliente(id)` busca o registro e preenche `formEdicao` com `patchValue`. | `GET /api/v1/clientes/{id}` |
| Salvar alterações | `atualizarCliente()` envia o formulário de edição e recarrega a lista após o sucesso. | `PUT /api/v1/clientes/{id}` |
| Excluir | `excluirCliente(id)` solicita confirmação, envia a requisição e recarrega a lista após o sucesso. | `DELETE /api/v1/clientes/{id}` |

No back-end, a exclusão altera `ativo` para `0`. Como a próxima listagem retorna apenas clientes ativos, o registro deixa de aparecer na tabela da interface.

### Configuração HTTP utilizada

O arquivo [app.config.ts](https://github.com/Safforcks/web-clientes/blob/main/src/app/app.config.ts) já inclui `provideHttpClient()` nos providers da aplicação.

No componente, o cliente HTTP e a URL da API são definidos assim:

```typescript
private http = inject(HttpClient);
private apiUrl = "http://localhost:8080/api/v1/clientes";
```

A listagem armazena o resultado em `clientes = signal<any[]>([])`. O template consulta esse signal para renderizar os registros e exibir a quantidade de clientes.

Cadastro, edição e exclusão utilizam `responseType: "text"`, de acordo com as mensagens retornadas pelo controller. Um trecho do cadastro implementado é:

```typescript
this.http.post(
  this.apiUrl,
  this.formCadastro.value,
  { responseType: "text" }
).subscribe((mensagem) => {
  alert(mensagem);
  this.formCadastro.reset();
  this.ngOnInit();
});
```

As consultas recebem JSON. Nas operações de escrita, a mensagem textual é apresentada com `alert`; a exclusão também utiliza `confirm` antes de enviar a requisição.

O projeto acessa a API diretamente pela URL absoluta da porta `8080`. Não há arquivo de proxy configurado no front-end atual. A origem `http://localhost:4200` corresponde à configuração de CORS da API.

### Validações dos formulários

Os formulários de cadastro e edição aplicam estas regras no Angular:

| Campo | Validação implementada no web-clientes |
| --- | --- |
| Nome | Obrigatório, com pelo menos 6 caracteres. |
| E-mail | Obrigatório e validado por `Validators.email`. |
| CPF | Obrigatório, com exatamente 11 dígitos numéricos, sem pontuação. |
| Telefone | Obrigatório, com exatamente 11 dígitos numéricos, sem pontuação. |

O template exibe mensagens para campos tocados e inválidos e desabilita os botões de envio enquanto o formulário está inválido.

A validação do CPF verifica o formato de 11 dígitos, sem calcular dígitos verificadores. Essas regras pertencem à interface Angular: o comportamento do back-end continua sendo o descrito em [Regras e comportamento atual](#regras-e-comportamento-atual).

### Executar a solução integrada

Primeiro, prepare o PostgreSQL, crie a tabela e inicie a API conforme a seção [Executando localmente](#executando-localmente). Mantenha o back-end em execução.

Em outro terminal, fora da pasta da API, clone e inicie o front-end:

```bash
git clone https://github.com/Safforcks/web-clientes.git
cd web-clientes
npm ci
npm start
```

Utilize Node.js e npm compatíveis com as dependências declaradas no [package.json do web-clientes](https://github.com/Safforcks/web-clientes/blob/main/package.json). O comando `npm ci` instala as dependências conforme o lockfile, e `npm start` executa o script `ng serve` do projeto.

Abra [http://localhost:4200](http://localhost:4200). A tela realiza a listagem inicial. Cadastre um cliente, edite seus dados e, se desejar testar a exclusão lógica, confirme a exclusão pela interface. Confira o campo `ativo` no banco para verificar que a linha foi preservada.

Para executar em outros endereços, ajuste a URL `apiUrl` do front-end e a origem permitida em `CorsConfiguration.java` conforme o ambiente.


## Operação e problemas comuns

| Sintoma | O que verificar |
| --- | --- |
| `no configuration file provided` | Execute o Compose na pasta que contém `docker-compose.yml`, ou informe o caminho com `-f`. |
| Conexão recusada no banco | Confira containers, logs e a porta `5435` em `ConnectionFactory.java`. |
| Tabela `clientes` inexistente | Execute o script no banco `bd-apiclientes`; o health check não cria a tabela. |
| Autenticação PostgreSQL falha | Compare o Compose e a fábrica Java e confira com quais valores o volume foi inicializado. |
| pgAdmin não conecta ao banco | Dentro do pgAdmin, use `postgres:5432`; na máquina local, use `localhost:5435`. |
| 500 ao cadastrar ou editar | Confira campos ausentes, comprimentos das colunas, conectividade e a mensagem retornada. |
| CPF formatado causa erro | A coluna comporta 11 caracteres; o back-end não remove pontos ou traço. |
| Edição ou exclusão retorna 404 | O ID pode não existir ou já estar inativo. |
| GET por ID retorna 200 sem dados | É o contrato atual para um cliente não encontrado ou inativo. |
| Angular acusa erro após cadastro com HTTP 200 | Configure `responseType: 'text'` nas operações que retornam texto. |
| Erro de CORS | Confira protocolo, host e porta do front-end; a origem liberada é `http://localhost:4200`. |
| Interface não alcança a API | Confira se o back-end está iniciado em `localhost:8080` e se `apiUrl` em `web-clientes/src/app/app.ts` corresponde ao endereço da API. |
| Lombok não gera métodos | Confira dependências e processamento de anotações na IDE/compilação. |
| Compilação falha por versão Java | Utilize JDK 21 e confira o Java utilizado pelo wrapper. |
| Dependência não resolvida | Confira acesso aos repositórios e disponibilidade das versões declaradas no `pom.xml`. |

Para consultar logs e encerrar o ambiente:

```bash
docker compose logs -f postgres
docker compose down
```

O comando `down` preserva os volumes. **`docker compose down -v` remove os volumes e apaga os clientes e as configurações persistidas do pgAdmin.** Use essa opção somente para descartar o ambiente local.

A imagem do pgAdmin usa a tag `latest`, sem fixar uma versão específica.

## Fontes e referências

O comportamento documentado foi extraído dos arquivos atuais do repositório:

- [Controller e respostas HTTP](src/main/java/br/com/software/api_clientes/controllers/ClienteController.java)
- [Repositório e condições de cliente ativo](src/main/java/br/com/software/api_clientes/repositories/ClienteRepository.java)
- [Entidade e campos ocultos no JSON](src/main/java/br/com/software/api_clientes/entities/Cliente.java)
- [Fábrica de conexões](src/main/java/br/com/software/api_clientes/factories/ConnectionFactory.java)
- [Configuração de CORS](src/main/java/br/com/software/api_clientes/config/CorsConfiguration.java)
- [Esquema SQL](src/main/resources/scripts/schema.sql)
- [Configuração Spring](src/main/resources/application.yaml), [dependências Maven](pom.xml) e [Compose](docker-compose.yml)
- [Teste de carregamento do contexto](src/test/java/br/com/software/api_clientes/ApiClientesApplicationTests.java)

A integração com a interface foi verificada no repositório [web-clientes](https://github.com/Safforcks/web-clientes):

- [app.ts — chamadas HTTP, formulários, validações e estado da lista](https://github.com/Safforcks/web-clientes/blob/main/src/app/app.ts)
- [app.html — tabela, modais e mensagens de validação](https://github.com/Safforcks/web-clientes/blob/main/src/app/app.html)
- [app.config.ts — configuração do HttpClient](https://github.com/Safforcks/web-clientes/blob/main/src/app/app.config.ts)
- [package.json — dependências e scripts](https://github.com/Safforcks/web-clientes/blob/main/package.json)
- [angular.json — configuração de execução e Bootstrap](https://github.com/Safforcks/web-clientes/blob/main/angular.json)

Referências oficiais para os exemplos e a configuração:

- [Angular — Configuração do HttpClient](https://angular.dev/guide/http/setup)
- [Angular — Requisições, tipos de resposta e Observables](https://angular.dev/guide/http/making-requests)
- [Spring Boot — Porta HTTP](https://docs.spring.io/spring-boot/how-to/webserver.html)
- [springdoc-openapi — Swagger UI e OpenAPI](https://springdoc.org/getting-started.html)
- [PostgreSQL 16 — CREATE TABLE](https://www.postgresql.org/docs/16/sql-createtable.html)
- [Docker Compose — Referência](https://docs.docker.com/reference/compose-file/)
- [Lombok — @Data](https://projectlombok.org/features/Data)
