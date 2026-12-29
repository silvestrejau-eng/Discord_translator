# Telegram Translator Android — MVP 0.2

Projeto Android independente dentro deste repositório. Não altera o aplicativo Discord Translator que permanece na raiz.

## Configuração
- Tradução recebida: idioma identificado para português.
- Envio: automático para o último idioma não português detectado.
- Idiomas: todos os idiomas disponibilizados pela biblioteca ML Kit, sujeitos ao suporte da biblioteca.
- Telegram Web no Chrome Android.

## Limitações desta compilação
Este é um protótipo. A árvore de acessibilidade do Chrome pode não expor todas as mensagens do Telegram Web. A sobreposição mostra um bloco de tradução, não acompanha cada balão. O idioma automático usa o último idioma estrangeiro detectado na tela, não o idioma confirmado de cada destinatário/conversa. A leitura de notificações não está implementada. É necessário testar no aparelho real antes de uso regular.

## Compilar pelo GitHub Actions
A automação `.github/workflows/telegram-translator.yml` compila este projeto separadamente. Em Actions, selecione "Build Telegram Translator APK" e execute manualmente. O artefato esperado é `telegram-translator-debug-apk`, contendo `app-debug.apk`.

## Segurança
O serviço de acessibilidade pode ler texto apresentado na tela. Ative somente se compreender essa permissão. Não use para capturar senhas, códigos de autenticação ou conteúdo privado de terceiros. A tradução ML Kit é executada no dispositivo depois que os modelos necessários são baixados.
