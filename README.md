# Учебная платформа

Курсовой проект по дисциплине ORM-фреймворки для Java: веб-приложение образовательной платформы.

---

## Стек технологий

| Компонент                   | Версия / реализация |
|-----------------------------|---|
| Java                        | 21 |
| Spring Boot                 | 3.5.14 (Web MVC, Data JPA, Validation, Actuator, Test) |
| Hibernate ORM               | 6.6.x (в составе Spring Boot) |
| PostgreSQL (+H2 для тестов) | 17 |
| springdoc-openapi           | 2.8.17 |
| JaCoCo                      | 0.8.13 |
| Тесты                       | JUnit 5, AssertJ, MockMvc, Mockito, Spring Boot Test |
| Сборка                      | Maven |

---

## Быстрый старт

### Запуск через Docker Compose

В репозитории есть `Dockerfile` и `docker-compose.yml` (PostgreSQL + приложение).

```bash
docker compose up -d --build
```

По умолчанию:

- Приложение - <http://localhost:8080>
- PostgreSQL - `localhost:5432`, БД `edu_platform`, пользователь `edu_app`

Остановка: `docker compose down`.

Параметры подключения через DB_URL, DB_USERNAME, DB_PASSWORD, DDL_AUTO

Профили Spring (`SPRING_PROFILES_ACTIVE` по умолчанию `dev`):


- `dev` - PostgreSQL, демо-данные включаются через `APP_SEED_DATA`;
- `prod` - PostgreSQL, `ddl-auto: validate`, демо-данные отключены по умолчанию;
- `test` - H2 в режиме PostgreSQL, `ddl-auto: create-drop`, без демо-данных; используется интеграционными тестами.

В `application*.yml` пароли и другие чувствительные данные не хранятся.

### Проверка работы

```bash
curl http://localhost:8080/api/courses              # 2 демо-курса
curl "http://localhost:8080/api/courses?tag=Hibernate"
curl http://localhost:8080/api/users                # 6 пользователей с профилями
curl http://localhost:8080/v3/api-docs | head -c 300
```

- Swagger UI: <http://localhost:8080/swagger-ui.html>
- Actuator: /actuator/health, /actuator/info

Все эндпоинты, схемы DTO, параметры и коды ответов описаны в Swagger UI - <http://localhost:8080/swagger-ui.html>.

---

## Демонстрационные данные

DemoDataSeeder:

- Активен при `app.seed-data=true`;
- Создает данные через сервисы, то есть проходит реальную бизнес-логику.

Состав демо-набора:

- **6 пользователей**: администратор (`admin@edu.local`); преподаватели Иван Петров (`ivan.petrov@edu.local`) и Анна Смирнова (`anna.smirnova@edu.local`); студенты Алексей Соколов (`alexey.sokolov@edu.local`), Мария Кузнецова (`maria.kuznetsova@edu.local`), Дмитрий Волков (`dmitry.volkov@edu.local`).
- **3 категории** и **7 тегов** (`Java`, `Hibernate`, `JPA`, `PostgreSQL`, `Spring`, `REST`, `Docker`).
- **2 курса**:
  1. "Основы Hibernate и JPA" - 2 модуля, 4 урока, 2 задания, квиз из 3 вопросов (10 + 20 + 10 баллов, проходной 60 %);
  2. "Spring Boot: проектирование REST API" - 1 модуль, 1 урок, 1 задание, квиз из 1 вопроса.
- **4 записи на курсы**: Алексей (ACTIVE, Hibernate), Мария (COMPLETED, Hibernate + сертификат `CERT-ГГГГ-000002`), Дмитрий (Hibernate и REST).
- **Алексей**: сдал задание на 92/100 (GRADED), прошел квиз на 40/40 (100 %), завершил урок, получил уведомления `SUBMISSION_GRADED` и `QUIZ_RESULT`.
- **Мария**: отправила второе задание (SUBMITTED, без оценки), завершила курс и получила сертификат, оставила отзыв на 5 звезд.
- **Дмитрий**: прошел квиз курса по Spring Boot.
- **Иван Петров**: получил уведомления `SUBMISSION_RECEIVED` и `REVIEW_RECEIVED`.

---

## Архитектура проекта

```
src/main/java/com/mephi/eduplatform
├── EduPlatformApplication.java      
├── config
│   ├── DemoDataSeeder.java          
│   ├── OpenApiConfig.java           
│   └── WebConfig.java               
├── dto                            
│   ├── UserDtos.java, CatalogDtos.java, CourseDtos.java, EnrollmentDtos.java,
│   ├── AssignmentDtos.java, QuizDtos.java, ReviewDtos.java
├── entity                           
├── exception                        
├── repository                       
├── service                          
│   ├── UserService, CategoryService, TagService, CourseService, ModuleService, LessonService,
│   ├── EnrollmentService, EnrollmentPolicy, LessonProgressService, AssignmentService,
│   ├── SubmissionService, QuizService, QuizEvaluator, ReviewService, NotificationService,
│   └── CertificateService
└── web                              
```

---

## Модель данных

### Перечисления

| Enum | Значения |
|---|---|
| `Role` | `STUDENT`, `TEACHER`, `ADMIN` |
| `EnrollmentStatus` | `ACTIVE`, `COMPLETED`, `CANCELLED` |
| `SubmissionStatus` | `SUBMITTED`, `GRADED` |
| `QuestionType` | `SINGLE_CHOICE`, `MULTIPLE_CHOICE` |
| `NotificationType` | `ENROLLMENT`, `ASSIGNMENT_CREATED`, `SUBMISSION_RECEIVED`, `SUBMISSION_GRADED`, `QUIZ_RESULT`, `COURSE_COMPLETED`, `REVIEW_RECEIVED`, `GENERAL` |


### Сущности и связи

| Сущность | Таблица | Ключевые поля | Связи |
|---|---|---|---|
| `User` | `users` | `id`, `name`, `email` (unique), `role`, `createdAt` | 1:1 `profile`; 1:M - преподаваемые курсы, записи, сдачи заданий, результаты квизов, отзывы, прогресс, уведомления |
| `Profile` | `profiles` | `id`, `bio`, `avatarUrl`, `phone` | владелец FK `user_id` (unique) → `users` |
| `Category` | `categories` | `id`, `name` (unique), `description` | 1:M `courses` |
| `Tag` | `tags` | `id`, `name` (unique) | M:N `courses` через `course_tag` |
| `Course` | `courses` | `id`, `title`, `description`, `durationHours`, `startDate`, `published`, `createdAt` | M:1 `category`, M:1 `teacher`; M:N `tags`; 1:M `modules`, `enrollments`, `reviews` |
| `Module` | `modules` | `id`, `title`, `description`, `orderIndex` | M:1 `course`; 1:M `lessons`; 1:1 `quiz` (обратная сторона) |
| `Lesson` | `lessons` | `id`, `title`, `content`, `videoUrl`, `orderIndex` | M:1 `module`; 1:M `assignments`, `progressRecords` |
| `LessonProgress` | `lesson_progress` | `id`, `completed`, `completedAt` | M:1 `student`, M:1 `lesson` |
| `Assignment` | `assignments` | `id`, `title`, `description`, `dueDate`, `maxScore` | M:1 `lesson`; 1:M `submissions` |
| `Submission` | `submissions` | `id`, `content`, `status`, `score`, `feedback`, `submittedAt`, `gradedAt` | M:1 `assignment`, M:1 `student` |
| `Quiz` | `quizzes` | `id`, `title`, `timeLimitMinutes`, `passingScorePercentage` | владелец FK `module_id` (unique) → `modules`; 1:M `questions`, `submissions` |
| `Question` | `questions` | `id`, `text`, `type`, `points`, `orderIndex` | M:1 `quiz`; 1:M `options` |
| `AnswerOption` | `answer_options` | `id`, `text`, `correct`, `orderIndex` | M:1 `question` |
| `QuizSubmission` | `quiz_submissions` | `id`, `score`, `maxScore`, `percentage`, `passed`, `takenAt` | M:1 `quiz`, M:1 `student` |
| `Enrollment` | `enrollments` | `id`, `status`, `enrolledAt`, `completedAt` | M:1 `course`, M:1 `student`; 1:1 `certificate`|
| `Certificate` | `certificates` | `id`, `certificateNumber` (unique), `issuedAt` | владелец FK `enrollment_id` (unique) → `enrollments` |
| `CourseReview` | `course_reviews` | `id`, `rating`, `comment`, `createdAt`, `updatedAt` | M:1 `course`, M:1 `student`; unique (`course_id`, `student_id`) |
| `Notification` | `notifications` | `id`, `type`, `title`, `message`, `read`, `createdAt` | M:1 `recipient` → `users` |

---

## REST API

Базовый путь - `/api`.

### Пользователи и активность

| Метод | Путь | Назначение |
|---|---|---|
| `POST` | `/api/users` | Создать пользователя вместе с профилем |
| `GET` | `/api/users?role=STUDENT` | Список (опциональный фильтр по роли) |
| `GET` | `/api/users/{id}` | Пользователь с профилем |
| `PUT` | `/api/users/{id}` | Обновить пользователя и профиль |
| `DELETE` | `/api/users/{id}` | Удалить пользователя с учебными данными |
| `GET` | `/api/users/{userId}/enrollments` | Записи студента |
| `GET` | `/api/users/{userId}/submissions` | Сдачи заданий студента |
| `GET` | `/api/users/{userId}/quiz-results` | Результаты квизов студента |
| `GET` | `/api/users/{userId}/progress?courseId=` | Прогресс по урокам (опционально по курсу) |
| `GET` | `/api/users/{userId}/certificates` | Сертификаты студента |
| `GET` | `/api/users/{userId}/reviews` | Отзывы студента |
| `GET` | `/api/users/{userId}/notifications` | Уведомления пользователя |
| `PATCH` | `/api/users/{userId}/notifications/read-all` | Отметить все прочитанными → `{"updated": N}` |

### Каталог: категории и теги

| Метод | Путь | Назначение |
|---|---|---|
| `POST` / `GET` | `/api/categories` | Создать / список категорий |
| `GET` / `PUT` / `DELETE` | `/api/categories/{id}` | Получить / изменить / удалить (если нет курсов) |
| `POST` / `GET` | `/api/tags` | Создать / список тегов |
| `GET` / `PUT` / `DELETE` | `/api/tags/{id}` | Получить / изменить / удалить (отвязав от курсов) |

### Курсы, модули, уроки

| Метод | Путь | Назначение |
|---|---|---|
| `POST` | `/api/courses` | Создать курс (с тегами) |
| `GET` | `/api/courses?categoryId=&teacherId=&tag=&search=` | Список курсов (сводные DTO) с фильтрами |
| `GET` | `/api/courses/{id}` | Полное дерево курса: модули → уроки → задания, квиз-сводка, теги |
| `PUT` / `DELETE` | `/api/courses/{id}` | Обновить / удалить курс (каскадно) |
| `POST` / `GET` | `/api/courses/{courseId}/modules` | Добавить модуль / список модулей |
| `GET` / `PUT` / `DELETE` | `/api/modules/{moduleId}` | Получить / изменить / удалить модуль (с уроками и квизом) |
| `POST` / `GET` | `/api/modules/{moduleId}/lessons` | Добавить урок / список уроков |
| `GET` / `PUT` / `DELETE` | `/api/lessons/{lessonId}` | Получить / изменить / удалить урок (с заданиями, сдачами, прогрессом) |
| `POST` | `/api/lessons/{lessonId}/complete?studentId=` | Завершить урок студентом (идемпотентно) |

### Записи, сертификаты, отзывы

| Метод | Путь | Назначение |
|---|---|---|
| `POST` | `/api/courses/{courseId}/enroll?studentId=` | Записать студента на курс |
| `GET` | `/api/courses/{courseId}/enrollments` | Записи на курс |
| `GET` | `/api/enrollments/{id}` | Получить запись |
| `POST` | `/api/enrollments/{id}/complete` | Завершить обучение и выдать сертификат |
| `GET` | `/api/enrollments/{id}/certificate` | Сертификат записи |
| `DELETE` | `/api/enrollments/{id}` | Отменить запись (сертификат удаляется каскадом) |
| `GET` | `/api/certificates/{id}` | Сертификат по id |
| `POST` | `/api/courses/{courseId}/reviews?studentId=` | Добавить отзыв |
| `GET` | `/api/courses/{courseId}/reviews` | Отзывы курса |
| `GET` / `PUT` / `DELETE` | `/api/reviews/{id}` | Получить / изменить / удалить отзыв |

### Задания, сдачи, оценивание

| Метод | Путь | Назначение |
|---|---|---|
| `POST` | `/api/lessons/{lessonId}/assignments` | Создать задание |
| `GET` | `/api/lessons/{lessonId}/assignments` | Задания урока |
| `GET` | `/api/assignments?lessonId=&courseId=` | Список заданий с фильтрами |
| `GET` / `PUT` / `DELETE` | `/api/assignments/{id}` | Получить / изменить / удалить задание (со сдачами) |
| `POST` | `/api/assignments/{assignmentId}/submit?studentId=` | Отправить решение |
| `GET` | `/api/assignments/{assignmentId}/submissions` | Сдачи задания |
| `GET` | `/api/submissions?assignmentId=&studentId=` | Список сдач с фильтрами |
| `GET` / `PUT` / `DELETE` | `/api/submissions/{id}` | Получить / изменить текст (до оценки) / удалить |
| `POST` | `/api/submissions/{id}/grade` | Оценить сдачу (`score`, `feedback`) |

### Квизы

| Метод | Путь | Назначение |
|---|---|---|
| `POST` | `/api/modules/{moduleId}/quiz` | Создать квиз с вопросами и вариантами |
| `GET` | `/api/modules/{moduleId}/quiz` | Квиз модуля (студенческий вид, без правильных ответов) |
| `GET` | `/api/quizzes/{id}` | Квиз для студента (флаги `correct` скрыты) |
| `GET` | `/api/quizzes/{id}/manage` | Квиз для преподавателя (с `correct`) |
| `PUT` / `DELETE` | `/api/quizzes/{id}` | Изменить параметры / удалить квиз (с вопросами и результатами) |
| `POST` | `/api/quizzes/{id}/questions` | Добавить вопрос |
| `PUT` / `DELETE` | `/api/questions/{id}` | Изменить / удалить вопрос (с вариантами) |
| `POST` | `/api/quizzes/{id}/take?studentId=` | Пройти квиз (`{"answers": {"<questionId>": [<optionId>, ...]}}`) |
| `GET` | `/api/quizzes/{id}/results` | Результаты квиза |

### Уведомления

| Метод | Путь | Назначение |
|---|---|---|
| `GET` | `/api/notifications/{id}` | Получить уведомление |
| `PATCH` | `/api/notifications/{id}/read` | Отметить прочитанным |
| `DELETE` | `/api/notifications/{id}` | Удалить уведомление |

### Примеры `curl`

```bash
# Создать студента
curl -i -X POST http://localhost:8080/api/users \
  -H "Content-Type: application/json" \
  -d '{"name":"New Student","email":"new.student@edu.local","role":"STUDENT","bio":"Hello"}'

# Создать курс (201)
curl -i -X POST http://localhost:8080/api/courses \
  -H "Content-Type: application/json" \
  -d '{
    "title":"Spring Data JPA: практика",
    "description":"Практический курс",
    "categoryId":1,
    "teacherId":2,
    "durationHours":16,
    "startDate":"2026-09-01",
    "published":true,
    "tags":["Spring","JPA"]
  }'

# Записать студента №4 на курс №1 (201; повторно - 409)
curl -i -X POST "http://localhost:8080/api/courses/1/enroll?studentId=4"

# Завершить урок №1 студентом №4
curl -i -X POST "http://localhost:8080/api/lessons/1/complete?studentId=4"

# Отправить решение задания №2 студентом №6 (201)
curl -i -X POST "http://localhost:8080/api/assignments/2/submit?studentId=6" \
  -H "Content-Type: application/json" \
  -d '{"content":"Мое решение: JOIN FETCH для коллекций и @EntityGraph для to-one связей."}'

# Оценить сдачу №3
curl -i -X POST http://localhost:8080/api/submissions/3/grade \
  -H "Content-Type: application/json" \
  -d '{"score":88,"feedback":"Хорошая работа!"}'

# Пройти демо-квиз №1 студентом №6 (все правильные ответы - 40/40)
curl -i -X POST "http://localhost:8080/api/quizzes/1/take?studentId=6" \
  -H "Content-Type: application/json" \
  -d '{"answers":{"1":[1],"2":[4,5,6],"3":[8]}}'

# Ошибка валидации: 400 с fieldErrors
curl -i -X POST http://localhost:8080/api/users \
  -H "Content-Type: application/json" \
  -d '{"name":"","email":"not-an-email","role":null}'

# 404 по несуществующему курсу
curl -i http://localhost:8080/api/courses/999999
```

Пример тела квиза при создании (`POST /api/modules/{moduleId}/quiz`):

```json
{
  "title": "Итоговый тест по второму модулю",
  "timeLimitMinutes": 10,
  "passingScorePercentage": 60,
  "questions": [
    {
      "text": "Что делает @Transactional(readOnly = true)?",
      "type": "SINGLE_CHOICE",
      "points": 10,
      "options": [
        { "text": "Оптимизирует транзакцию для чтения и отключает dirty checking", "correct": true },
        { "text": "Запрещает любые SELECT-запросы", "correct": false }
      ]
    },
    {
      "text": "Выберите верные утверждения про orphanRemoval = true",
      "type": "MULTIPLE_CHOICE",
      "points": 20,
      "options": [
        { "text": "Удаляет дочернюю сущность, удаленную из коллекции", "correct": true },
        { "text": "Работает вместе с cascade = CascadeType.ALL", "correct": true },
        { "text": "Отключает ленивую загрузку", "correct": false }
      ]
    }
  ]
}
```

---

## Валидация и единый формат ошибок

Все ошибки централизованно обрабатываются `GlobalExceptionHandler` в едином формате `ApiError`.

**Входные DTO** проверяются Bean Validation (`@Valid` в контроллерах): `@NotBlank`, `@Email`, `@Size`, `@NotNull`, `@Positive`, `@Min`, `@Max`, вложенные `@Valid` для вопросов/вариантов, `@NotBlank` на элементах коллекций.

Формат `ApiError`:

```json
{
  "timestamp": "2026-12-26T15:00:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Ошибка валидации запроса",
  "path": "/api/users",
  "fieldErrors": {
    "email": "Некорректный формат email",
    "name": "Имя обязательно"
  }
}
```

---

## Swagger / OpenAPI и Actuator

- Swagger UI: `/swagger-ui.html`.
- Actuator: `GET /actuator/health`, `GET /actuator/info`.

---

## Тесты и покрытие кода

Запуск:

```bash
mvn -B test        # только тесты
mvn -B verify      # тесты + отчет JaCoCo + проверка порогов + сборка jar
```

Покрытие JaCoCo: **строки - 96,9 %**, **ветви - 81,3 %**. Пороги в `pom.xml`: `LINE ≥ 0.85`, `BRANCH ≥ 0.70` - при снижении сборка падает.

| Тестовый класс | Что проверяет |
|---|---|
| `RepositoryCrudIntegrationTest` | CRUD всех сущностей, связи 1:1 / 1:M / M:N, каскады и ограничения |
| `CourseManagementIntegrationTest` | Жизненный цикл курса, модулей и уроков, фильтры, защита справочников от удаления |
| `EnrollmentIntegrationTest` | Запись на курс, завершение с сертификатом, уведомления |
| `AssignmentSubmissionIntegrationTest` | Задания, сдача, оценивание, уведомления |
| `QuizIntegrationTest` | Создание квиза, прохождение, подсчет результата, видимость правильных ответов |
| `QuizEvaluatorTest` | Модульная проверка подсчета баллов и проходного процента |
| `ReviewAndNotificationIntegrationTest` | Отзывы, уведомления, категории и теги, сертификаты |
| `LazyLoadingIntegrationTest` | Ленивая загрузка, `LazyInitializationException` вне транзакции и стратегии загрузки |
| `RestApiIntegrationTest` | REST CRUD, коды ответов и формат ошибок |
| `RestLearningApiIntegrationTest` | Учебные сценарии через REST, централизованные ошибки |
| `SeededDataTest` | Демо-данные, идемпотентность сидера, OpenAPI/Swagger/Actuator |

---

## CI

Workflow `.github/workflows/ci.yml` запускается на push и pull request в `main`/`master`, а также вручную. Два job'а:

1. **`build-and-test`** - checkout, JDK 21 (Temurin) с кэшем Maven, `mvn -B verify` (тесты, пороги JaCoCo, сборка), публикация отчета JaCoCo и surefire-отчетов при ошибке.
2. **`docker-smoke-test`** - `docker compose up -d --build`, ожидание `UP` от `/actuator/health`, Python smoke-проверка демо-данных, REST API и OpenAPI, логи при падении, `docker compose down -v`.
