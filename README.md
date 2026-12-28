# JardiNaHora: API

Demonstração do mapa, com posição simulada: <https://jardinahora.github.io/frontend/>.

Java 17, Spring Boot 3 e PostgreSQL.

```bash
mvn test -DskipTests=false            # testes, com banco em memória
sh banco/testar.sh                    # testa as mudanças do banco, em um PostgreSQL de teste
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
| `SIMULATE_POSITION` | `true` só em demonstração ou no computador: inventa uma posição quando não há sinal. Padrão: desligado |
| `NOTIFICATION_PROXIMITY_INTERVAL_MINUTES` | Espera entre dois avisos de proximidade para a mesma pessoa. Padrão: 15 |
| `ADMIN_EMAIL` | E-mail Google que recebe o papel `ADMIN` ao entrar. Opcional |

## Quem pode o quê

| Papel | Acesso |
| --- | --- |
| Sem login | `GET /position`, `GET /special-occurrence/public`, confirmar o e-mail e pedir de novo a confirmação |
| `USER`, `DRIVER` | Ler viagens, trajetos, veículos e ocorrências; receber notificações |
| `ADMIN` | Tudo, incluindo usuários, veículos, ocorrências e exclusões |

Toda escrita do painel precisa do cabeçalho `X-XSRF-TOKEN` com o valor do cookie `XSRF-TOKEN`.

Quem erra a senha 5 vezes seguidas, do mesmo endereço, espera 15 minutos. `POST /user/{email}/{papel}` dá um acesso e `DELETE` retira `DRIVER` ou `ADMIN`. A perda vale na hora, e a última pessoa com `ADMIN` não pode perdê-lo (409). A conta de `ADMIN_EMAIL` recebe o acesso de volta ao entrar.

## Corrigir e apagar

`DELETE /vehicle/{id}` só esconde o veículo; `POST /vehicle/{id}/restore` desfaz. Veículos e viagens têm `version`: quem envia no `PUT` a versão que abriu recebe 409 se outra pessoa mudou antes.

## Posição

O ESP32 envia os dados para `POST /api/embedded-system/data`, com o cabeçalho `X-Device-Key`. `GET /position` devolve a posição mais recente, se tiver até 30 segundos. Sem dado recente, responde 204, sem corpo. Com `SIMULATE_POSITION=true`, devolve uma posição simulada, com `simulated: true`.

## Ocorrências

Mudam os horários de alguns dias, como em feriado ou evento. `GET /special-occurrence` lista na ordem de registro, `POST` registra e `DELETE /special-occurrence/{id}` apaga.

```json
{"type": "ADD", "startDate": "2026-12-22", "endDate": "2026-12-23", "startTime": "22:00", "endTime": "22:10",
 "destination": "METRO", "numberOfTrips": 2, "reason": "Evento"}
```

`type` é `REMOVE` (cancela as viagens do intervalo) ou `ADD` (acrescenta). `destination` (`CAMPUS` ou `METRO`) e `numberOfTrips` valem só para `ADD`. Datas e horas são as do campus.

`GET /special-occurrence/public` não pede login: traz só as mudanças de hoje em diante, sem o motivo, que é texto livre e pode citar pessoas.

## Banco

A API aplica ao iniciar os arquivos de `src/main/resources/db/migration`, em ordem, uma vez cada um. Para mudar o banco, crie o próximo arquivo; nunca edite um que já rodou. Um banco criado pelas versões anteriores é reconhecido e mantém os dados.

Antes de publicar uma versão que muda o banco, com `PGHOST`, `PGUSER`, `PGPASSWORD` e `PGDATABASE` definidos:

```bash
sh banco/copiar.sh jardinahora.copia                                                          # cópia
sh banco/contar.sh > antes.txt                                                                # repita depois e compare
createdb volta && PGDATABASE=volta sh banco/restaurar.sh jardinahora.copia                    # prova que a cópia abre
```

Para voltar atrás, veja `banco/desfazer`. A cópia tem dados pessoais: não envie ao Git.

## Login com painel e API em endereços diferentes

O navegador não entrega ao painel o cookie de outro domínio. Para o login e as escritas, publique a API sob o endereço do painel, por um proxy. O proxy precisa enviar `X-Forwarded-For` e `X-Forwarded-Proto` com os valores que ele mesmo viu: sem isso, a API conta as senhas erradas de todos como se viessem de um só lugar. A página `/demonstracao` não precisa disso.
