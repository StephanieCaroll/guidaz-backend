# ⚙️ Guidaz API (Back-end REST Spring Boot)

![GitHub repo size](https://img.shields.io/github/repo-size/StephanieCaroll/guidaz-backend?style=for-the-badge)
![GitHub forks](https://img.shields.io/github/forks/StephanieCaroll/guidaz-backend?style=for-the-badge)
![GitHub issues](https://img.shields.io/github/issues/StephanieCaroll/guidaz-backend?style=for-the-badge)
![GitHub pull requests](https://img.shields.io/github/issues-pr/StephanieCaroll/guidaz-backend?style=for-the-badge)
![Java](https://img.shields.io/badge/Java-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-6DB33F?style=for-the-badge&logo=spring-boot&logoColor=white)
![Spring Security](https://img.shields.io/badge/Spring_Security-6DB33F?style=for-the-badge&logo=springsecurity&logoColor=white)
![MySQL](https://img.shields.io/badge/MySQL-4479A1?style=for-the-badge&logo=mysql&logoColor=white)

> **A Guidaz API** é o back-end em **Java + Spring Boot** responsável pelas regras de negócio, autenticação JWT, persistência relacional e integração com o aplicativo mobile **Guidaz** (`Ionic` + `Angular`). Centraliza toda a jornada de gestão de instrutores autônomos de direção e alunos: cadastro/documentação, pacotes e pagamentos via Pix, agenda e bloqueios, aulas, saldo de horas, avaliações e notificações[cite: 2, 3].

---

## 📂 Repositórios do Projeto

O sistema da Guidaz é dividido em dois repositórios integrados:

- 📱 **Front-end (Mobile App):** [StephanieCaroll/Guidaz](https://github.com/StephanieCaroll/Guidaz)
- ⚙️ **Back-end (API REST Spring Boot):** [StephanieCaroll/guidaz-backend](https://github.com/StephanieCaroll/guidaz-backend)

---

## ✨ Sobre o Back-end

O back-end resolve a fragmentação operacional da rotina de instrutores autônomos e alunos por meio de uma API RESTful organizada em camadas (`controller`, `service`, `repository`, `model`, `dto`, `security`, `exception` e `config`), garantindo consistência transacional, controle de permissões e validação de regras de negócio[cite: 2, 3].

### Principais Tecnologias e Recursos
- **Linguagem & Framework:** Java (JDK 17+) e Spring Boot.
- **Persistência & Dados:** Spring Data JPA / Hibernate com banco relacional **MySQL** e *seeder* automático de catálogo de pacotes (`PacoteCatalogoSeeder`)[cite: 2, 3].
- **Segurança:** Spring Security com autenticação baseada em **JWT** (`JwtAuthFilter`, `JwtService`, `UsuarioAutenticado`) e hash/validação de senhas (`SenhaService`)[cite: 2].
- **Tratamento de Erros:** `GlobalExceptionHandler` padronizando exceções de domínio (`RegraNegocioException`, `RecursoNaoEncontradoException`, `AcessoNegadoException`, `DadoInvalidoException`)[cite: 2].
- **Automação:** Job de expiração de pedidos (`PedidoExpiracaoJob`) e validações de cadastro (`ValidadorCadastro`)[cite: 2].

---

## 🚀 Funcionalidades da API

- 🔐 **Autenticação & Segurança:** Login/autenticação com emissão de token JWT e controle de acesso por perfil[cite: 2].
- 👨‍🎓 **Gestão de Alunos:** Cadastro, consulta, atualização, remoção e dados vinculados à jornada do aluno[cite: 2, 3].
- 🚗 **Gestão de Instrutores & Documentos:** Cadastro, listagem/consulta, atualização de perfil/veículo/categorias e envio/gestão de documentos de instrutores (`DocumentoInstrutorController`)[cite: 2].
- 📦 **Catálogo de Pacotes & Pedidos Pix:** Consulta de pacotes disponíveis (`PacoteController`), criação de pedidos, registro de comprovante Pix e aprovação/rejeição/cancelamento de pedidos (`PedidoPacoteController`, `PedidoPacoteService`)[cite: 2, 3].
- 📅 **Agenda, Disponibilidade & Bloqueios:** Configuração de disponibilidade do instrutor, geração de *slots* livres e bloqueio pontual de horários (`DisponibilidadeInstrutorController`, `BloqueioAgendaController`)[cite: 2, 3].
- 🚘 **Aulas, Saldo de Horas & Avaliações:** Agendamento de aulas, conclusão com validação de horário, histórico, resumo/saldo de horas e avaliações (`AulaController`, `AulaService`, `HorasService`, `AvaliacaoService`, `HistoricoService`)[cite: 2, 3].
- 🔔 **Notificações:** Consulta e gerenciamento de notificações de eventos da plataforma (`NotificacaoController`, `NotificacaoService`)[cite: 2].

---

## 🗂️ Estrutura de Pacotes (`src/main/java/guidaz_api`)

```text
guidaz_api/
├── config/       # Configuração de segurança (JWT/CORS), Web e seeder de pacotes
├── controller/   # Endpoints REST (auth, usuario, pedido, agenda, aula, notificacao)
├── dto/          # Objetos de requisição e resposta por domínio
├── exception/    # Exceções de negócio e tratamento global de erros HTTP
├── model/        # Entidades JPA e enums (Usuario, Aluno, Instrutor, Aula, PedidoPacote, etc.)
├── repository/   # Interfaces Spring Data JPA
├── security/     # Filtro JWT, geração/validação de token e usuário autenticado
├── service/      # Regras de negócio, cálculo de horas, avaliações, expiração e notificações
└── util/         # Serviços de senha e validação de cadastro
```

---

## 💻 Pré-requisitos

Antes de começar, certifique-se de atender aos seguintes requisitos:
- **Java Development Kit (JDK 17 ou superior)**.
- **Maven** (ou utilize o Maven Wrapper `./mvnw` / `mvnw.cmd` incluído no repositório).
- **MySQL** instalado e rodando localmente na porta `3306`.
- Editor de código / IDE (recomendado: **VS Code** ou **IntelliJ IDEA**).
- Cliente HTTP para testes de API (opcional: **Postman** ou **Insomnia**).
---

## 🚀 Como Executar o Projeto (Full-Stack)

Como o Front-end e o Back-end funcionam em conjunto, siga os passos abaixo para iniciar ambos os ambientes:

### 1. Configurando o Banco de Dados e o Back-end (API Spring Boot)

O back-end utiliza MySQL. Antes de rodar a aplicação, você precisa configurar o banco de dados e as variáveis de ambiente:

**Passo A: Criar o Banco de Dados**  
No seu MySQL (via Workbench ou terminal), execute o comando para criar o banco vazio:
```sql
CREATE DATABASE guidaz_db;
```

**Passo B: Configurar o arquivo `.env`**  
Na raiz da pasta do back-end (`guidaz-backend`), crie um arquivo chamado `.env` e adicione a senha do seu usuário root do MySQL:
```env
DB_PASSWORD=sua_senha_aqui
```
*(Atenção: Certifique-se de que o arquivo `.env` está listado no seu `.gitignore` para não subir para o repositório)*

**Passo C: Configurar o `application.properties`**  
Verifique se o arquivo `src/main/resources/application.properties` está com as seguintes configurações para ler o `.env` e gerenciar as tabelas automaticamente:
```properties
# Conexão com o MySQL Local
spring.datasource.url=jdbc:mysql://localhost:3306/guidaz_db?createDatabaseIfNotExist=true&serverTimezone=UTC
spring.datasource.username=root
spring.datasource.password=${DB_PASSWORD}
spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver

# Configurações Críticas do Hibernate
spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=true
spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.MySQLDialect
```

**Passo D: Rodar o Back-end**  
Abra um terminal na pasta do repositório do back-end (`guidaz-backend`):

```bash
# No Linux/macOS
./mvnw spring-boot:run

# No Windows (CMD/PowerShell)
mvnw.cmd spring-boot:run
```
O servidor da API iniciará em `http://localhost:8080` e criará as tabelas necessárias no MySQL automaticamente.

### 2. Configurando e Rodando o Front-end (Ionic/Angular)
Abra um segundo terminal na pasta do repositório do front-end (`Guidaz`):

```bash
# Entre no diretório do front-end
cd Guidaz

# Instale as dependências
npm install

# Inicie o aplicativo no navegador (simulando mobile)
ionic serve
```
Acesse `http://localhost:8100` no seu navegador.

---

## 🔌 Documentação da API & Exemplos para o Postman

Abaixo estão os principais endpoints expostos pelo Back-end para integração com o aplicativo mobile. Você pode importá-los diretamente no **Postman** com a URL base: `http://localhost:8080/api`.

### 👨‍🎓 Alunos (`/api/alunos`)

- **Cadastrar Aluno**
  - **POST**: `http://localhost:8080/api/alunos/cadastrar`
  - *Exemplo de Body (JSON):*
    ```json
    {
      "nome": "João da Silva",
      "email": "joao@email.com",
      "senha": "senha123",
      "telefone": "11988887777"
    }
    ```

- **Listar Todos os Alunos**
  - **GET**: `http://localhost:8080/api/alunos`

- **Atualizar Aluno**
  - **PUT**: `http://localhost:8080/api/alunos/{id}`
  - *Exemplo de URL:* `http://localhost:8080/api/alunos/1`

- **Deletar Aluno**
  - **DELETE**: `http://localhost:8080/api/alunos/{id}`
  - *Exemplo de URL:* `http://localhost:8080/api/alunos/1`

---

### 🚗 Instrutores (`/api/instrutores`)

- **Cadastrar Instrutor**
  - **POST**: `http://localhost:8080/api/instrutores/cadastrar`
  - *Exemplo de Body (JSON):*
    ```json
    {
      "nome": "Carlos Direção",
      "email": "carlos.instrutor@email.com",
      "senha": "senha456",
      "cnh": "12345678900"
    }
    ```

- **Listar Instrutores:** `GET` `http://localhost:8080/api/instrutores`
- **Atualizar Instrutor:** `PUT` `http://localhost:8080/api/instrutores/{id}`
- **Deletar Instrutor:** `DELETE` `http://localhost:8080/api/instrutores/{id}`
- **Documentos do Instrutor:** Endpoints gerenciados por `DocumentoInstrutorController`.

### 📦 Pacotes & Pedidos (`/api/pacotes`, `/api/pedidos-pacote`)
- **Catálogo de Pacotes:** `PacoteController`
- **Pedidos de Pacote & Pix:** `PedidoPacoteController` (criação de pedido, envio de comprovante Pix, aprovação, rejeição e cancelamento).

### 📅 Agenda, Aulas & Notificações
- **Disponibilidade do Instrutor:** `DisponibilidadeInstrutorController`
- **Bloqueio de Agenda:** `BloqueioAgendaController`
- **Aulas & Avaliações:** `AulaController` (agendamento, conclusão de aula, histórico, resumo de horas e avaliação)
- **Notificações:** `NotificacaoController`.
---

## 👥 Equipe e Divisão de Tarefas

Abaixo estão os membros responsáveis pelo desenvolvimento do MVP e suas respectivas áreas de atuação na plataforma:

| Desenvolvedor(a) | Responsabilidade Principal no Código (MVP) |
| :--- | :--- |
| **Stephanie Caroline** | **UX/UI & Autenticação:** Implementação do Design System do Figma, componentização global, rotas iniciais e telas de Login/Cadastro (`pages/auth`). |
| **Ariely Lopes** | **Disponibilidade:** Lógica da tela de `agenda-disponibilidade` do Instrutor, permitindo bloquear horários e gerar os *slots* livres. |
| **Lucas Gabriel** | **Gestão de Alunos:** Estruturação da tela de `gestao-alunos` do Instrutor, incluindo vinculação de pacotes e listagem da base de estudantes. |
| **Anthony Gabriel** | **Agendamento Aluno:** Lógica da tela `agendamento-aulas`, permitindo ao aluno buscar *slots* livres e realizar reservas na agenda do instrutor. |
| **Carlos Gabriel** | **Checkout & Pix:** Lógica das telas `pacotes` e `pagamento-pix`, implementando fluxo de upload/conferência de comprovante Pix. |
| **Gabriel Pacheco** | **Saldo e Histórico:** Lógica das telas `saldo-aulas` e `historico-avaliacoes`, calculando horas contratadas vs. pendentes e sistema de 1 a 5 estrelas. |

---

## 🌿 Como criar e enviar sua própria Branch no GitHub

Se você estiver desenvolvendo uma nova funcionalidade ou correção, é fundamental criar uma branch separada para não alterar o código principal (`main`) diretamente. Siga o passo a passo:

1. **Crie uma nova branch e já mude para ela:**
   ```bash
   git checkout -b nome-da-sua-branch


2. **Adicione os arquivos que você modificou ou criou:**
    ```bash
    git add .

3. **Salve (commit) as suas alterações com uma mensagem descritiva:**
   ```bash
   git commit -m "feat: descrição do que você fez"

4. **Envie a sua nova branch para o GitHub pela primeira vez:**
   ```bash
   git push -u origin nome-da-sua-branch

> (Nota: O parâmetro -u cria a ligação entre a sua máquina e o GitHub. Nas próximas vezes que for enviar atualizações para essa mesma branch, bastará digitar git push).

5. **Volte para a branch principal (main):**
   Quando terminar o trabalho na sua branch ou precisar verificar o código original, você pode mudar de volta para a branch principal usando o comando:
   ```bash
   git checkout main
6. **Atualize a sua branch local (Recomendado):**
   Sempre que voltar para a main, é importante baixar qualquer código novo que possa ter sido aprovado e enviado para o GitHub:
   ```bash
   git pull origin main

## 👥 Colaboradores
Agradecemos às seguintes pessoas que contribuíram para este projeto:

<table>
  <tr>
    <td align="center">
      <a href="https://github.com/anthonygg081" title="Anthony Gabriel">
        <img src="https://github.com/anthonygg081.png" width="100px;" alt="Foto do Anthony"/><br>
        <sub><b>Anthony Gabriel</b></sub>
      </a>
    </td>
    <td align="center">
      <a href="https://github.com/arielyllopes" title="Ariely Lopes">
        <img src="https://github.com/arielyllopes.png" width="100px;" alt="Foto da Ariely"/><br>
        <sub><b>Ariely Lopes</b></sub>
      </a>
    </td>
    <td align="center">
      <a href="https://github.com/carlos-gds" title="Carlos Gabriel">
        <img src="https://github.com/carlos-gds.png" width="100px;" alt="Foto do Carlos"/><br>
        <sub><b>Carlos Gabriel</b></sub>
      </a>
    </td>
    <td align="center">
      <a href="https://github.com/gabrielJv-p" title="Gabriel Pacheco">
        <img src="https://github.com/gabrielJv-p.png" width="100px;" alt="Foto do Gabriel"/><br>
        <sub><b>Gabriel Pacheco</b></sub>
      </a>
    </td>
    <td align="center">
      <a href="https://github.com/lucasand-dev1" title="Lucas Gabriel">
        <img src="https://github.com/lucasand-dev1.png" width="100px;" alt="Foto do Lucas"/><br>
        <sub><b>Lucas Gabriel</b></sub>
      </a>
    </td>
    <td align="center">
      <a href="https://github.com/StephanieCaroll" title="Stephanie Caroline">
        <img src="https://github.com/StephanieCaroll.png" width="100px;" alt="Foto da Stephanie"/><br>
        <sub><b>Stephanie Caroline</b></sub>
      </a>
    </td>
  </tr>
</table>

---

## 📫 Como Contribuir para a Guidaz

Para contribuir com o projeto, siga estas etapas:

1. Faça um fork deste repositório.
2. Crie uma branch para a sua feature:
   ```bash
   git checkout -b minha-feature
   ```
3. Faça suas alterações e confirme-as:
   ```bash
   git commit -m 'feat: nova funcionalidade'
   ```
4. Envie para a branch principal:
   ```bash
   git push origin minha-feature
   ```
5. Abra um Pull Request.

---

## 🤝 Contribuições

Sinta-se à vontade para contribuir com este projeto!

💡 Sugira novas funcionalidades e melhorias.  
🐛 Relate bugs ou problemas encontrados.  
📚 Compartilhe recursos ou ideias para o design e arquitetura.