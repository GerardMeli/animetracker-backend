# AnimeTracker Backend (Kotlin + Spring Boot + Maven)

Backend centralisé servant de passerelle API pour l'application Android **AnimeTracker**.

## Fonctionnalités
- **Point d'entrée unique** (`/api/v1/{provider}/...`) pour toutes les APIs externes :
  `jikan`, `anilist`, `tmdb`, `rawg`, `freetogame`, `gamerpower`, `mangadex`, `consumet`, `tracemoe`, `saucenao`.
- **Sécurisation des clés API** : les clés `TMDB_API_KEY`, `RAWG_API_KEY` et `SAUCENAO_API_KEY` sont injectées côté serveur.
- **Cache Caffeine par provider** : réduit les erreurs 429 (rate-limit) et accélère les réponses.
- **Protection par clé applicative** (`X-App-Key`) activable via `GATEWAY_AUTH_ENABLED=true`.
- **Support Multipart** pour la recherche d'image (Trace.moe / SauceNAO) et GraphQL POST (AniList).

## Lancer en local

```bash
export TMDB_API_KEY="votre_cle_tmdb"
export RAWG_API_KEY="votre_cle_rawg"
export SAUCENAO_API_KEY="votre_cle_saucenao"

mvn spring-boot:run
```

## Vérifier
- Liste des providers : `GET http://localhost:8080/api/v1/providers`
- Healthcheck : `GET http://localhost:8080/actuator/health`
- Exemple Jikan : `GET http://localhost:8080/api/v1/jikan/top/anime`

## Côté Android (`AnimeTracker`)
Depuis l'émulateur Android, `localhost` correspond à `http://10.0.2.2:8080`.
Il suffit de remplacer les `baseUrl` dans `data/remote/` par :
- Jikan : `http://10.0.2.2:8080/api/v1/jikan/`
- AniList : `http://10.0.2.2:8080/api/v1/anilist/`
- TMDB : `http://10.0.2.2:8080/api/v1/tmdb/`
- RAWG : `http://10.0.2.2:8080/api/v1/rawg/`
- FreeToGame : `http://10.0.2.2:8080/api/v1/freetogame/`
- GamerPower : `http://10.0.2.2:8080/api/v1/gamerpower/`
- MangaDex : `http://10.0.2.2:8080/api/v1/mangadex/`
- Consumet : `http://10.0.2.2:8080/api/v1/consumet/`
- Trace.moe : `http://10.0.2.2:8080/api/v1/tracemoe/`
- SauceNAO : `http://10.0.2.2:8080/api/v1/saucenao/`
