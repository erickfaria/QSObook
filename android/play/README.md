# Google Play listing and first release

## Store listing

Use these drafts for the Brazilian Portuguese listing. Provide a developer support email that you control. Use the original QSObook artwork in [icon.png](icon.png) and [feature-graphic.png](feature-graphic.png). Capture at least two phone screenshots from the Android app with fictitious records. The QSO workspace and Notebook show the two main workflows.

| Field | Value |
| --- | --- |
| App name | QSObook |
| Default listing language | Portuguese (Brazil) |
| Type | App |
| Pricing | Free |
| Application ID | `io.github.erickfaria.qsobook` |
| Short description | Caderno livre de radioamadorismo. Registre e consulte seus QSOs offline. |

### Full description

QSObook é um caderno de radioamadorismo de código aberto. Registre indicativos e contatos, acompanhe participantes em rodadas e consulte seu histórico no celular. O caderno funciona offline e guarda os dados no aparelho.

- Registre QSOs com modo, faixa e observações.
- Pesquise contatos anteriores e consulte o cadastro local de estações.
- Importe e exporte contatos em ADIF, ou salve um backup completo do caderno.
- Ative o mapa e a consulta ao RadioID se quiser usar esses serviços.

### Release notes

Primeira versão para Android. Inclui registro de QSOs, rodadas, histórico, cadastro local de estações e ferramentas de backup e ADIF.

## First publication

1. Set up the developer account in [Play Console](https://play.google.com/console). Google charges a one-time US$25 registration fee. Follow the identity verification prompts. New personal accounts also need to verify access to a real Android device using the Play Console mobile app. [Account setup](https://support.google.com/googleplay/android-developer/answer/6112435) · [Device verification](https://support.google.com/googleplay/android-developer/answer/14316361)
2. Choose **Create app**, select **App**, choose **Free** and enter **QSObook**. Keep the application ID from the release bundle for future versions. [Create your app](https://support.google.com/googleplay/android-developer/answer/9859152)
3. Test the debug APK on a phone using the [Android smoke checklist](../README.md#build). Add the store listing assets and screenshots, select the relevant countries and complete the dashboard declarations, including content rating, target audience, ads, app access and data safety. The app opens without a demo account. [Play Console dashboard](https://support.google.com/googleplay/android-developer/answer/9859454) · [Listing assets](https://support.google.com/googleplay/android-developer/answer/9866151)
4. Publish [the exact privacy page](../../docs/privacy.html) at a public HTTPS URL that anyone can open. The app links to the same policy offline. One hosting option is GitHub Pages from the repository's `/docs` folder after the release changes are merged. Verify that `https://erickfaria.github.io/QSObook/privacy.html` opens in a signed-out browser before using it in Play Console. For Data safety, review the actual RadioID lookup, map tiles and Nominatim behavior described in the policy, including the data sent by optional features. Follow Google's definitions for each category and the transfer exceptions. [User data policy](https://support.google.com/googleplay/android-developer/answer/10144311) · [Data safety instructions](https://support.google.com/googleplay/android-developer/answer/10787469)
5. Create the upload key once on your own computer, back it up privately and sign the release AAB using the steps below. In Play Console enable Play App Signing and upload the **signed AAB** to **Internal testing**. Install it from the tester opt-in link, make sure it starts without internet and check the Play pre-launch findings if available. [App signing](https://developer.android.com/studio/publish/app-signing) · [Testing tracks](https://support.google.com/googleplay/android-developer/answer/9845334)
6. For personal accounts created after November 13, 2023, run a **closed test** with at least **12 testers enrolled continuously for 14 days** and then apply for production access. Collect real feedback during the test. Internal testing does not count toward the closed-test requirement. Submit the production release after Play grants access. [Closed-test requirements](https://support.google.com/googleplay/android-developer/answer/14151465)

The first release offers the full notebook for free. Play Billing is a later release task and requires a configured Play product and checkout testing. Keep the source revision used to build each released AAB available under AGPL-3.0.

## Sign the first AAB

Use the unsigned release bundle produced by Gradle and run these commands from the `android/` directory. The tools prompt you for the keystore password. Keep the key outside Git and store a protected backup. If you already created the key, reuse it and skip `keytool -genkeypair`.

```sh
keytool -genkeypair -v -storetype PKCS12 -keystore /private/path/qsobook-upload.p12 \
  -alias qsobook-upload -keyalg RSA -keysize 2048 -validity 10000

jarsigner -keystore /private/path/qsobook-upload.p12 \
  -signedjar app/build/outputs/bundle/release/qsobook-play-0.1.0.aab \
  app/build/outputs/bundle/release/app-release.aab qsobook-upload

jarsigner -verify app/build/outputs/bundle/release/qsobook-play-0.1.0.aab
```

Preserve the upload key for updates and increment the version code on each subsequent upload. The signed bundle uses the production application ID. The debug APK keeps a separate application ID and its own local notebook.
