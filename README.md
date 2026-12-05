# SportCast

Aplicação Android (Kotlin, CameraX) para filmar jogos com o marcador desenhado no vídeo.
Igual à AndebolCast, mas para vários desportos. Instala-se ao lado da AndebolCast.

## Desportos (botão azul em cima, à direita)
| Desporto | Marcador | Extras |
|---|---|---|
| Ténis | sets · jogos · ponto (0, 15, 30, 40, AD), tie-break aos 6-6, melhor de 3 sets | serviço (●), «↶» desfaz o último ponto |
| Futebol | golos, cronómetro, 1ª/2ª parte e prolongamentos | – |
| Andebol | golos, cronómetro, suspensões de 2' (máx. 3) | como na AndebolCast |
| Voleibol | sets · pontos, sets de 25 (15 no 5.º) com 2 de diferença, melhor de 5 | «↶» desfaz o último ponto |
| Hóquei em patins | golos, cronómetro, cartão azul (2'), faltas de equipa | faltas a vermelho à 10.ª |
| Basquetebol | pontos com +1 / +2 / +3, 4 quartos e prolongamentos | faltas de equipa por quarto (vermelho à 5.ª) |

Mudar de desporto começa um jogo novo (pergunta antes, se houver jogo a meio); nomes, cores e logótipos
das equipas mantêm-se. Não se muda de desporto durante a gravação. O desporto fica guardado.
Os tipos de destaque, os botões, o marcador do vídeo, o nome dos ficheiros e o comando por outro telemóvel
seguem o desporto escolhido.

## Criar o APK
Cada envio para o ramo `main` compila, testa e publica o APK `SportCast.apk` em **Releases** (Actions → Criar APK SportCast).

## Acesso
No primeiro arranque cria-se um utilizador e uma palavra-passe (guardados só no telemóvel, como resumo PBKDF2). Volta a pedir-se ao abrir a app, depois de 5 minutos fora dela, ou em Opções → Bloquear agora. 5 erros seguidos bloqueiam 30 s, e a espera duplica. «Esqueci-me» apaga a conta e os dados da app.

## Pastas
- Vídeos e destaques: `Filmes/SportCast`
- Logótipo: `app/src/main/res/drawable-nodpi/logo_sportcast.jpg` (+ `emblema.png`, `icone_redondo.png` e os ícones em `mipmap-*`)

**Mantenha este repositório privado:** `native/debug.keystore` é a chave que assina o APK.
