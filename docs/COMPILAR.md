# Compilar o app

Precisa de JDK 21 (completo, com `javac`), Gradle 9 e Android SDK com `platforms/android-37.0` e `build-tools/37.0.0`.

    echo "sdk.dir=/caminho/do/Android/Sdk" > app-android/local.properties
    bash app-android/compilar.sh

O script roda os testes e gera `app-debug.apk`. Se as ferramentas não estiverem no PATH, ou se o projeto ficar em um disco de rede, crie `app-android/ambiente.local` (ignorado pelo Git):

    export JAVA_HOME=/caminho/jdk21
    GRADLE=/caminho/gradle/bin/gradle
    SAIDA_LOCAL=/disco/rapido/sobrevia

## Instalar

    adb install app-debug.apk

Precisa de Android 13 ou mais novo. No celular, abra o app, informe o endereço e a [chave](CHAVE.md) da pulseira e toque em **Permitir leitura do Maps**. Depois, **Ligar painel** e **Testar na pulseira**. Se o Android falar em "configuração restrita": **Configurações → Aplicativos → SobreVia → ⋮ → Permitir configurações restritas**.

O acesso a notificações é uma permissão ampla. O código usa apenas as de navegação do Google Maps: veja `LeitorMaps.kt`.

## USB no Linux

Se o `adb` disser "no permissions", crie `/etc/udev/rules.d/51-android.rules` (o exemplo é para Samsung), recarregue as regras e reconecte o cabo:

    SUBSYSTEM=="usb", ATTR{idVendor}=="04e8", MODE="0660", TAG+="uaccess"

    sudo udevadm control --reload-rules
    adb kill-server
