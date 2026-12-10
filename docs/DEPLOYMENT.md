# Despliegue y publicación — ZeitBuilder

Guía de la estrategia de ramas y del pipeline automático de publicación al
JetBrains Marketplace.

## Estrategia de ramas (GitHub Flow)

- **`main`** — única rama de larga vida, siempre desplegable y protegida.
  Cada merge a `main` publica una versión nueva al canal **stable** del
  Marketplace de forma automática.
- **`beta`** — rama de pre-releases. Cada push publica al canal **beta**
  (versiones tipo `1.2.0-beta.0`), pensado para probar antes de estabilizar.
- **Ramas de trabajo efímeras** — `feat/*`, `fix/*`, `chore/*`. Se abren desde
  `main`, se integran por Pull Request y se borran al mergear.
- No usamos `develop` ni `release/*`: para un plugin de un mantenedor añaden
  fricción sin aportar valor.

El versionado es **automático** a partir de los mensajes de commit
([Conventional Commits](https://www.conventionalcommits.org)):

| Prefijo de commit | Efecto en la versión |
|-------------------|----------------------|
| `feat:`           | minor (1.**x**.0)    |
| `fix:` / `perf:`  | patch (1.0.**x**)    |
| `feat!:` o `BREAKING CHANGE:` en el cuerpo | major (**x**.0.0) |
| `docs:` / `chore:` / `ci:` / `build:` / `refactor:` | **no** publica |

Si un merge a `main` solo trae commits que no bumpean versión, el workflow
termina en verde sin publicar nada.

## Flujo de trabajo diario

1. `git switch -c feat/mi-cambio` desde `main`.
2. Commits con Conventional Commits.
3. Abrir Pull Request hacia `main`. Corre la CI (`test` + `buildPlugin`).
4. Merge del PR → se dispara **Release & Publish**: calcula versión, corre
   tests + Plugin Verifier, firma, publica al canal stable, crea el tag y el
   GitHub Release.

Para una beta: mergear/push a la rama `beta` en lugar de `main`.

## Pasos de configuración inicial (una sola vez)

Estos pasos son manuales porque tocan la configuración de GitHub, no el código.

### 1. Renombrar `master` → `main`

En **GitHub → Settings → Branches → Default branch**, usa el botón de renombrar
`master` a `main`. GitHub actualiza los PRs abiertos automáticamente.

Luego, en tu clon local:

```bash
git branch -m master main
git fetch origin
git branch -u origin/main main
git remote set-head origin -a
```

### 2. Crear la rama `beta`

```bash
git switch main
git switch -c beta
git push -u origin beta
```

### 3. Proteger `main` (y opcionalmente `beta`)

En **Settings → Branches → Add branch ruleset** (o *Branch protection rule*)
para `main`:

- Require a pull request before merging.
- Require status checks to pass → selecciona el check **`build-test`** de la CI.
- Require branches to be up to date before merging.
- (Recomendado) Require linear history.
- Bloquear pushes directos.

### 4. Secrets del repositorio

En **Settings → Secrets and variables → Actions → New repository secret**:

| Secret | Obligatorio | Para qué |
|--------|-------------|----------|
| `PUBLISH_TOKEN` | Sí | Token del Marketplace para publicar el plugin |
| `CERTIFICATE_CHAIN` | Recomendado | Cadena de certificado para firmar el plugin |
| `PRIVATE_KEY` | Recomendado | Clave privada de firma |
| `PRIVATE_KEY_PASSWORD` | Recomendado | Contraseña de la clave privada |

> `GITHUB_TOKEN` lo provee GitHub Actions automáticamente; no hay que crearlo.

Si no configuras los secrets de firma, el pipeline **igual publica**, pero sin
firmar (el `build.gradle.kts` omite la firma cuando faltan). Se recomienda
firmar para el canal stable.

#### Obtener `PUBLISH_TOKEN`

En <https://plugins.jetbrains.com> → tu perfil → **My Tokens** → genera un token
con permiso de publicación y pégalo en el secret `PUBLISH_TOKEN`.

#### Generar el certificado de firma

Sigue la guía oficial
(<https://plugins.jetbrains.com/docs/intellij/plugin-signing.html>). En resumen:

```bash
# Clave privada
openssl genpkey -aes-256-cbc -algorithm RSA \
  -out private_encrypted.pem -pkeyopt rsa_keygen_bits:4096
# Clave sin cifrar equivalente (para PRIVATE_KEY)
openssl pkey -in private_encrypted.pem -out private.pem
# Certificado / cadena (para CERTIFICATE_CHAIN)
openssl req -key private.pem -new -x509 -days 3650 -out chain.crt
```

- `CERTIFICATE_CHAIN` = contenido de `chain.crt`.
- `PRIVATE_KEY` = contenido de `private.pem` (o `private_encrypted.pem` si usas
  contraseña).
- `PRIVATE_KEY_PASSWORD` = la contraseña que pusiste al generar la clave.

### 5. Canal beta en el Marketplace

Los plugins publicados en un canal que no sea *stable* (aquí, `beta`) no
aparecen en la búsqueda normal. Para instalarlos, en IntelliJ hay que añadir el
repositorio personalizado:

```
https://plugins.jetbrains.com/plugins/beta/list
```

(**Settings → Plugins → ⚙ → Manage Plugin Repositories**).

## Qué automatiza el pipeline

Archivo `.github/workflows/release.yml`:

1. Calcula la versión y el changelog desde los commits (`github-tag-action`).
2. Si no hay bump de versión, no publica.
3. Corre `test`, `verifyPlugin` (IntelliJ Plugin Verifier) y `publishPlugin`.
4. Firma el plugin si hay secrets de firma.
5. Publica al canal correspondiente (`default` para `main`, `beta` para `beta`).
6. Crea el tag y el GitHub Release con los artefactos adjuntos.

Archivo `.github/workflows/ci.yml`: corre `test` + `buildPlugin` en cada Pull
Request hacia `main`/`beta`.
