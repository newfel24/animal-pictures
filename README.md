# Animal Pictures

A small Spring Boot service that fetches random pictures of cats, dogs or bears from public APIs, saves them in an embedded database, and returns the last saved picture of an animal. It comes with a simple web page.

| Section | What you'll find |
|---|---|
| [Run it](#run-it) | Start it with Java 21, or with Docker only |
| [Use it](#use-it) | The web page, curl and HTTPie, the 2 endpoints and their errors |
| [Test it](#test-it) | 23 tests in 3 levels: unit, integration, end to end |
| [How it works](#how-it-works) | 2 sequence diagrams: fetch and save, then get the last picture |
| [Design](#design) | The classes in a UML diagram, then the decisions: fallback APIs, checks, all or nothing |
| [What I would add for production](#what-i-would-add-for-production) | The main changes for the API, the core and the providers |

## Run it

**Without Docker** (needs Java 21, nothing else: the Maven wrapper downloads Maven):

```bash
./mvnw spring-boot:run
```

On Windows: `mvnw.cmd spring-boot:run`. Or build the jar and run it: `./mvnw package` then `java -jar target/animal-pictures-0.0.1-SNAPSHOT.jar`.

**With Docker** (needs only Docker):

```bash
docker compose up --build
```

Then open **http://localhost:8080** for the web page.

To stop: `Ctrl+C`, then `docker compose down` with Docker. Add `-v` to also delete the saved pictures.

The database is H2, embedded in the app and stored in a file: `./data/` without Docker, a Docker volume with Docker. Pictures survive a restart. Nothing to install.

## Use it

3 ways to call the same API. Replace `dog` with `cat` or `bear`.

**The web page:** open **http://localhost:8080**, pick an animal and a count, then **Fetch and save**. The page shows what was saved, the last picture, and each API call it made, with the same call as a curl command.

**curl:**

```bash
# fetch 3 dog pictures and save them
curl -X POST "http://localhost:8080/api/pictures/dog?count=3"

# download the last saved dog picture (place.dog often sends a PNG, even with a .jpg name)
curl -o dog.jpg http://localhost:8080/api/pictures/dog/latest
```

**[HTTPie](https://httpie.io/cli):**

```bash
http POST :8080/api/pictures/dog count==3
http :8080/api/pictures/dog/latest > dog.jpg
```

| What | Request | Answer |
|---|---|---|
| Fetch and save pictures | `POST /api/pictures/{animal}?count=3` | `201` with what was saved |
| Get the last saved picture | `GET /api/pictures/{animal}/latest` | `200` with the image itself, its id in the `X-Picture-Id` header |

`{animal}` is `cat`, `dog` or `bear`. `count` is 1 to 10, and 1 if not given.

`POST` returns the facts about each saved picture, not the image:

```json
[
  {
    "id": 1,
    "animal": "dog",
    "contentType": "image/jpeg",
    "sizeBytes": 139911,
    "sourceUrl": "https://place.dog/240/273",
    "createdAt": "2026-12-21T18:21:01.868435Z"
  }
]
```

Errors come back as standard problem details JSON (RFC 9457):

```json
{
  "title": "Not Found",
  "status": 404,
  "detail": "No bear picture saved yet. Call POST /api/pictures/bear first."
}
```

| Case | Status |
|---|---|
| Unknown animal, or count not between 1 and 10 | `400` |
| No picture of that animal saved yet | `404` |
| Every picture API of that animal is down or sends something that is not a picture | `502` |

Health check: `GET /actuator/health`.

## Test it

```bash
./mvnw verify
```

23 tests in 3 levels. They need no internet (only the first build does, to download Maven and the libraries). The unit tests run first: if one fails, the build stops there.

| Level | Folder | Tests | What is real | What is faked |
|---|---|---|---|---|
| **1. Unit** | `core/`, `provider/`: same package as the class they test | `PictureServiceTest` (4), `HttpPictureProviderTest` (9) | 1 class at a time | Everything around it. For the HTTP client, a small local web server plays the picture APIs |
| **2. Integration** | `integration/` | `PictureApiIT` (8) | Both endpoints, the service and an in-memory H2 database | Only the `PictureProvider` |
| **3. End to end** | `endtoend/` | `AnimalPicturesEndToEndIT` (2) | The whole app, on a real port, called over HTTP | Only the picture websites, played by a local web server |

The end-to-end level covers 2 main scenarios: the first dog website is down and the second one answers, then every website is down. The details are tested in the levels below, which are faster.

`./mvnw test` runs only the unit tests. No test calls the live websites, so the build never fails because one of them is down.

## How it works

What happens on each request.

### Fetch and save: `POST /api/pictures/dog?count=3`

```mermaid
sequenceDiagram
    actor U as Client
    box transparent api
        participant C as PictureController
    end
    box transparent core
        participant S as PictureService
        participant D as PictureDatabase (H2)
    end
    box transparent provider
        participant H as HttpPictureProvider
    end
    participant W as Dog websites
    U->>C: POST /api/pictures/dog?count=3
    C->>S: fetchAndSavePictures(DOG, 3)
    loop 3 times
        S->>H: fetchPicture(DOG)
        H->>W: GET place.dog
        opt it fails or sends no picture
            H->>W: GET placedog.net
        end
        W-->>H: the image
        H-->>S: FetchedPicture
    end
    S->>D: saveAll(3 pictures)
    D-->>S: 3 pictures, with their ids
    S-->>C: 3 pictures
    C-->>U: 201, JSON list
```

A bad animal or count gets a `400` before any call. If every website fails for 1 picture, the answer is `502` and nothing is saved.

### Get the last picture: `GET /api/pictures/dog/latest`

```mermaid
sequenceDiagram
    actor U as Client
    box transparent api
        participant C as PictureController
    end
    box transparent core
        participant S as PictureService
        participant D as PictureDatabase (H2)
    end
    U->>C: GET /api/pictures/dog/latest
    C->>S: findLatestPicture(DOG)
    S->>D: findFirstByAnimalOrderByIdDesc(DOG)
    alt a dog picture is saved
        D-->>S: the picture with the highest id
        S-->>C: Picture
        C-->>U: 200, the image
    else none yet
        D-->>S: nothing
        S-->>C: PictureNotFoundException
        C-->>U: 404, JSON error
    end
```

## Design

### The classes

3 packages, 1 role each:

| Package | Role |
|---|---|
| `api` | The way in: reads the HTTP request, sends the answer or the error |
| `core` | The rules: fetch the pictures, then save them in the H2 database |
| `provider` | The way out: calls the picture websites, checks what they send, tries the next one if one fails |

```mermaid
classDiagram
    direction LR
    namespace api {
        class PictureController {
            fetchAndSavePictures()
            getLatestPicture()
        }
    }
    namespace core {
        class PictureService {
            fetchAndSavePictures()
            findLatestPicture()
        }
        class PictureProvider {
            <<interface>>
            fetchPicture()
        }
        class PictureDatabase {
            <<interface, H2>>
            saveAll()
            findFirstByAnimalOrderByIdDesc()
        }
    }
    namespace provider {
        class HttpPictureProvider {
            fetchPicture()
        }
    }
    PictureController --> PictureService : calls
    PictureService --> PictureProvider : asks for pictures
    PictureService --> PictureDatabase : saves and finds
    PictureProvider <|.. HttpPictureProvider : implements
```

`api` and `provider` depend on `core`, never the opposite. So a new picture website never touches the rules. Spring Data writes the code behind `PictureDatabase`.

Not drawn: the data (`Picture`, `FetchedPicture`, `PictureResponse`, `Animal`), the settings (`PictureProviderProperties`), and the errors (3 exceptions, turned into HTTP answers by `ApiExceptionHandler`).

### Decisions

| Decision | How it works |
|---|---|
| **Fallback APIs** | Each animal has a list of APIs in `application.properties`, tried in order. Cats: cataas.com, then placecats.com, because placekitten.com, named in the challenge, was down (error 521) when I built this. Dogs: place.dog, then placedog.net. Bears: placebear.com. Each failure is logged, and if all fail the answer is `502`, with every reason. |
| **Check what comes back** | A picture counts only with status `200`, an `image/*` type and at most 5 MB. |
| **All or nothing** | Fetch all the pictures, then save them in 1 transaction. If 1 fails, nothing is saved, and a slow API never holds the database. |
| **Last picture = highest id** | The database numbers the rows, so the highest id of an animal is the last one saved. |

## What I would add for production

The most useful changes only, in the same 3 parts as the code.

### `api`: the endpoints and the web page

- **Login and rate limits**, for example with an API gateway. Today, anyone who can reach the service can fill its database.
- **Big requests in the background.** Today the caller waits for every picture. `POST` would answer `202` right away, fetch in parallel, and the web page would show the progress.

### `core`: the rules and the database

- **PostgreSQL**, with Flyway for the table changes. The H2 file belongs to 1 running app. With PostgreSQL, several copies can share the same pictures.
- **Images in object storage** (for example S3), with only the link in the database. The database stays small and fast to back up.

### `provider`: the calls to the picture websites

- **Retries and a circuit breaker.** Try again after a short error, and stop calling a website that keeps failing.
- **Metrics and an alert for each website.** Today, when the second website takes over, the failure is only in the logs. The team should know a website is dying before the customers do.
- **Stricter checks on the images.** Stop the download at the size limit, not after it, and read the real type from the bytes: place.dog often labels a PNG as JPEG.

To run it on Kubernetes, I would add a Helm chart. The health checks it needs are already there: `/actuator/health/liveness` and `/actuator/health/readiness`.

---

Built with Claude Code, following AI-DLC (AI-Driven Development Life Cycle): for each requirement, the AI proposes a plan, I decide, it builds, and I review and test. The tests were checked by breaking the code on purpose, to see them fail. I'm happy to walk through the code, the prompts and the decisions.
