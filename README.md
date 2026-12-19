# Discord Translator — Android MVP 0.2.1

Aplicativo Android experimental para reconhecer texto visível na tela e exibir traduções em uma camada flutuante abaixo do texto original.

## Estado
Este repositório contém o código-fonte e a automação de compilação. O APK só será considerado pronto depois de a compilação do GitHub Actions concluir com sucesso e o arquivo ser validado. O posicionamento da sobreposição e a compatibilidade precisam ser testados no aparelho Android.

## Recursos
- Captura de tela autorizada pelo Android (MediaProjection).
- OCR local com ML Kit Text Recognition.
- Identificação de inglês e português.
- Tradução local nos dois sentidos com ML Kit Translation.
- Sobreposição flutuante abaixo do texto reconhecido.
- Notificação persistente enquanto a captura estiver ativa.
- Sem bot ou permissão administrativa no servidor Discord.

## Requisitos
- Android 8.0 (API 26) ou superior.
- Permissão para exibir sobre outros apps.
- Consentimento de captura de tela a cada sessão.
- Internet na primeira utilização para baixar os modelos inglês/português; depois, tradução local.

## Compilação
O GitHub Actions compila um APK debug em cada push na branch main ou master e também pode ser iniciado manualmente em Actions > Build Android APK.

Após uma execução bem-sucedida:
1. Abra a execução em Actions.
2. Baixe o artefato discord-translator-debug-apk.
3. Extraia o ZIP e instale app-debug.apk.
4. Autorize a instalação de apps desconhecidos, se solicitado.

## Uso
1. Abra Discord Translator e toque em Ativar tradução.
2. Autorize a sobreposição.
3. Toque novamente em Ativar tradução e aceite a captura.
4. Se o Android permitir escolher uma janela, selecione somente o Discord.
5. Volte ao Discord. A tradução aparece em uma camada flutuante.
6. Para encerrar, volte ao app e toque em Parar tradução.

## Privacidade e limitações
OCR e tradução são processados no aparelho. O app não envia texto a um servidor de tradução. A captura de tela pode conter qualquer conteúdo visível na área capturada. Somente texto visível e reconhecível é traduzido; imagens, stickers, GIFs e mensagens fora da tela não são tratados. A camada é externa ao Discord, portanto seu alinhamento pode variar com rolagem, zoom, rotação e barras do sistema. É um MVP experimental, não um produto validado em todos os aparelhos.

## Validação
A compilação de validação após a correção da notificação é acionada por este commit.


## Novidades de tradução
- Seleção do idioma de origem (incluindo detecção automática) e do idioma de destino.
- Exibição da tradução sobre a área do texto original reconhecido.
