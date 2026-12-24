# JardiNaHora: API

Demonstração do mapa, com posição simulada: <https://jardinahora.github.io/frontend/>.

Java 17, Spring Boot 3 e PostgreSQL.

```bash
mvn test -DskipTests=false            # testes, com banco em memória
docker build -t jardinahora-api .     # imagem para publicar
```

## Variáveis no perfil `prod`

| Variável | Uso |
| --- | --- |
| `PROD_DB_HOST`, `PROD_DB_PORT`, `PROD_DB_NAME`, `PROD_DB_USERNAME`, `PROD_DB_PASSWORD` | Banco PostgreSQL |
| `FRONTEND_URL` | Endereço do painel, sem barra no fim |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `GITHUB_CLIENT_ID`, `GITHUB_CLIENT_SECRET` | Login. Só para a demonstração, valores fictícios bastam |
| `DEVICE_KEY` | Chave que o ESP32 envia no cabeçalho `X-Device-Key`. Sem ela, a API recusa os dados do veículo |
| `MAIL_USERNAME`, `MAIL_PASSWORD` | Conta que envia a confirmação de cadastro. Opcional |
| `ADMIN_EMAIL` | E-mail Google que recebe o papel `ADMIN` ao entrar. Opcional |

## Quem pode o quê

| Papel | Acesso |
| --- | --- |
| Sem login | `GET /position` |
| `USER`, `DRIVER` | Ler viagens, trajetos e veículos; receber notificações |
| `ADMIN` | Tudo, incluindo usuários, veículos e exclusões |

Toda escrita do painel precisa do cabeçalho `X-XSRF-TOKEN` com o valor do cookie `XSRF-TOKEN`.

## Posição

O ESP32 envia os dados para `POST /api/embedded-system/data`, com o cabeçalho `X-Device-Key`. `GET /position` devolve a posição mais recente, se tiver até 30 segundos. Sem dado recente, devolve uma posição simulada, com `simulated: true`.

## Login com painel e API em endereços diferentes

O navegador não entrega ao painel o cookie de outro domínio. Para o login e as escritas, publique a API sob o endereço do painel, por um proxy. A página `/demonstracao` não precisa disso.
