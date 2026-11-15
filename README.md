# API Clientes

**Cadastro de clientes por HTTP, persistência em PostgreSQL e integração com Angular.**

A `api-clientes` é uma API REST desenvolvida em Java com Spring Boot. Ela permite cadastrar, listar, consultar por ID, editar e desativar clientes. O acesso ao banco utiliza JDBC e SQL parametrizado.

A API pode ser consumida por uma aplicação Angular: o front-end apresenta formulários e listas, enquanto o back-end recebe as requisições, executa as operações no PostgreSQL e devolve os resultados.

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

### Qual é o papel da API?

O Angular executa a interface no navegador: mostra a lista, captura os campos do formulário e apresenta mensagens. Ele chama a API por HTTP, sem acessar diretamente o PostgreSQL.

Ao cadastrar, o Angular envia o JSON para o `POST`. A API grava os dados e retorna uma mensagem. O front-end pode então fazer outro `GET` para atualizar a lista.

Na exclusão, o Angular chama `DELETE`. A API desativa o registro; uma nova listagem já não o inclui.

Os exemplos abaixo são sugestões para um projeto Angular separado. Esta documentação não adiciona um front-end ao repositório.

### Configurar o HttpClient

Em uma aplicação com configuração standalone, inclua `provideHttpClient()` nos providers existentes de `app.config.ts`. Preserve as demais configurações do seu projeto:

```typescript
import { ApplicationConfig } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';

export const appConfig: ApplicationConfig = {
  providers: [provideHttpClient()]
};
```

### Representar o contrato em TypeScript

```typescript
export interface Cliente {
  id: string;
  nome: string;
  email: string;
  cpf: string;
  telefone: string;
}

export type ClienteEntrada = Omit<Cliente, 'id'>;
```

O UUID é representado como `string`. Não inclua `ativo` ou `dataCadastro` no modelo de resposta, pois esses campos não são expostos pela API.

### Centralizar as chamadas em um serviço

Exemplo de `clientes.service.ts`, usando os tipos de um arquivo `cliente.ts` na mesma pasta:

```typescript
import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Cliente, ClienteEntrada } from './cliente';

@Injectable({ providedIn: 'root' })
export class ClientesService {
  private readonly http = inject(HttpClient);
  private readonly url = 'http://localhost:8080/api/v1/clientes';

  listar() {
    return this.http.get<Cliente[]>(this.url);
  }

  obterPorId(id: string) {
    return this.http.get<Cliente | null>(this.url + '/' + id);
  }

  cadastrar(dados: ClienteEntrada) {
    return this.http.post(this.url, dados, { responseType: 'text' });
  }

  atualizar(id: string, dados: ClienteEntrada) {
    return this.http.put(this.url + '/' + id, dados, {
      responseType: 'text'
    });
  }

  excluir(id: string) {
    return this.http.delete(this.url + '/' + id, {
      responseType: 'text'
    });
  }
}
```

**Por que usar `responseType: 'text'`?** O `HttpClient` espera JSON por padrão, mas as três operações de escrita desta API devolvem mensagens de texto. Sem essa configuração, o Angular pode tratar uma resposta HTTP de sucesso como falha de interpretação do corpo.

Os métodos retornam Observables. O código que consome o serviço precisa assiná-los, por exemplo com `subscribe` ou `AsyncPipe`, para disparar a requisição.

### Carregar uma lista e tratar falhas

Em um componente standalone, ajuste o caminho de importação ao seu projeto:

```typescript
import { Component, inject, OnInit, signal } from '@angular/core';
import { ClientesService } from './clientes.service';
import { Cliente } from './cliente';

@Component({
  selector: 'app-clientes',
  standalone: true,
  template: `
    <p>{{ mensagem() }}</p>
    @for (cliente of clientes(); track cliente.id) {
      <p>{{ cliente.nome }} — {{ cliente.email }}</p>
    }
  `
})
export class ClientesComponent implements OnInit {
  private readonly service = inject(ClientesService);

  readonly clientes = signal<Cliente[]>([]);
  readonly mensagem = signal('');

  ngOnInit() {
    this.service.listar().subscribe({
      next: dados => this.clientes.set(dados),
      error: () => this.mensagem.set('Não foi possível carregar os clientes.')
    });
  }
}
```

Depois de um cadastro, edição ou exclusão bem-sucedida, faça uma nova listagem ou atualize o estado local. Para `obterPorId`, trate também o resultado nulo; não dependa apenas do callback de erro para identificar um cliente ausente.

Validações no formulário melhoram a experiência, mas o back-end também precisa validar os dados. A versão atual ainda depende principalmente das restrições da tabela.

### Acesso direto ou proxy de desenvolvimento

O serviço acima chama a porta `8080` diretamente. Sirva o Angular em `http://localhost:4200` para corresponder ao CORS existente.

Outra opção é criar `src/proxy.conf.json` no projeto Angular:

```json
{
  "/api/**": {
    "target": "http://localhost:8080",
    "secure": false
  }
}
```

Inicie o front-end com:

```bash
ng serve --proxy-config src/proxy.conf.json
```

Nesse caso, altere apenas a URL base do serviço Angular para:

```typescript
private readonly url = '/api/v1/clientes';
```

O servidor de desenvolvimento encaminha as chamadas ao back-end. Reinicie o `ng serve` após modificar o proxy. Esse arquivo não configura o encaminhamento em produção; uma publicação precisa definir o endereço da API e, se necessário, o proxy e as origens permitidas do ambiente.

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
| Proxy não encaminha a chamada | Use URL relativa no serviço e inicie o CLI com o arquivo de proxy correto. |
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

## Evoluções possíveis

Os itens abaixo não estão implementados:

- Validar requisições com DTOs, campos obrigatórios, formatos e limites.
- Definir regras de unicidade para CPF e e-mail.
- Retornar 404 na consulta por ID ausente, 201 no cadastro e um contrato de erros consistente.
- Devolver o cliente criado ou seu identificador após o cadastro.
- Adicionar filtros, ordenação e paginação.
- Separar regras de negócio em uma camada de serviço e utilizar injeção de dependências.
- Externalizar a configuração JDBC e automatizar o esquema com migrações.
- Diferenciar falhas de entrada, conflitos e erros internos sem expor diretamente mensagens de exceção.
- Definir autenticação e autorização conforme o uso pretendido.
- Expandir os testes para os endpoints, a persistência e a exclusão lógica.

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

Referências oficiais para os exemplos e a configuração:

- [Angular — Configuração do HttpClient](https://angular.dev/guide/http/setup)
- [Angular — Requisições, tipos de resposta e Observables](https://angular.dev/guide/http/making-requests)
- [Angular — Proxy no servidor de desenvolvimento](https://angular.dev/tools/cli/serve)
- [Spring Boot — Porta HTTP](https://docs.spring.io/spring-boot/how-to/webserver.html)
- [springdoc-openapi — Swagger UI e OpenAPI](https://springdoc.org/getting-started.html)
- [PostgreSQL 16 — CREATE TABLE](https://www.postgresql.org/docs/16/sql-createtable.html)
- [Docker Compose — Referência](https://docs.docker.com/reference/compose-file/)
- [Lombok — @Data](https://projectlombok.org/features/Data)
