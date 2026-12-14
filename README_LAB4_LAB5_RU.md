# BookNest: Lab 4 + Lab 5

## Что изменилось

Исходные два Spring Boot 3.5.16 / Java 21 сервиса, React и два PostgreSQL сохранены. Добавлен Kafka 3.9.1 (один брокер KRaft, учебная конфигурация, без ZooKeeper). Событие `library.book-borrowed` содержит UUID события, ID выдачи, ID книги и дату. Имя читателя в Kafka не отправляется.

- `borrow-service`: проверяет книгу по REST, записывает выдачу и событие в `borrow_outbox` в одной транзакции. `BorrowEventProducer` отправляет ожидающие события через `KafkaTemplate` и отмечает отправку только после ответа Kafka.
- `book-service`: `BorrowEventConsumer` читает событие через `@KafkaListener`; в одной транзакции записывает UUID в `processed_borrow_events` и увеличивает `books.checkout_count`. Повторные события не увеличивают счётчик. Если книга уже удалена, событие отмечается обработанным без изменения счётчика.
- Flyway: `V4__borrow_outbox.sql` и `V5__checkout_statistics.sql`. Счётчик начинается с нуля и учитывает новые выдачи, а не старые демонстрационные записи.
- React показывает Checkouts; обновляет данные каждые 5 секунд.
- Семь групп YAML в `k8s/`: Namespace, ConfigMap, Secret, шесть Deployment, шесть Service и три PVC (18 объектов всего).

Outbox обеспечивает повторную попытку отправки после недоступности Kafka; доставка может быть повторной, поэтому Consumer устраняет дубликаты. Это локальная учебная система: нет репликации брокера, TLS и production-настроек; пароль `admin` — только демонстрационный.

## 1. Установить инструменты на Windows

Открыть Docker Desktop (Linux containers). В PowerShell установить недостающие инструменты:

```powershell
winget install -e --id Kubernetes.minikube
winget install -e --id Kubernetes.kubectl
```

Перезапустить терминал, проверить:

```powershell
docker version
minikube version
kubectl version --client
```

Docker Desktop: https://docs.docker.com/desktop/setup/install/windows-install/
Minikube: https://minikube.sigs.k8s.io/docs/start/
Kubectl: https://kubernetes.io/docs/tasks/tools/install-kubectl-windows/

## 2. Проверить через Docker Compose (по желанию)

Из корня проекта:

```powershell
docker compose up --build -d
docker compose ps
docker compose logs -f borrow-service book-service
```

Открыть http://localhost:5173. Перед Kubernetes освободить порт 5173: `docker compose down` (без `-v`, чтобы не удалять данные).

## 3. Lab 4 — запустить Minikube

В корне проекта:

```powershell
minikube start --driver=docker --cpus=4 --memory=6144
kubectl config use-context minikube
kubectl get nodes
minikube image build -t booknest-book-service:v2 ./book-service
minikube image build -t booknest-borrow-service:v2 ./borrow-service
minikube image build -t booknest-frontend:v2 ./frontend
```

Если 6 ГБ недоступны, попробуйте 4 ГБ; оставьте память для Windows. Не нужно отправлять Docker-образы в Docker Hub: они строятся в Minikube.

```powershell
kubectl apply -f k8s/00-namespace.yaml
kubectl apply -f k8s/01-config.yaml
kubectl apply -f k8s/02-book-db.yaml -f k8s/02-borrow-db.yaml -f k8s/03-kafka.yaml
kubectl -n booknest rollout status deployment/book-db --timeout=300s
kubectl -n booknest rollout status deployment/borrow-db --timeout=300s
kubectl -n booknest rollout status deployment/kafka --timeout=300s
kubectl apply -f k8s/04-book-service.yaml -f k8s/04-borrow-service.yaml
kubectl -n booknest rollout status deployment/book-service --timeout=300s
kubectl -n booknest rollout status deployment/borrow-service --timeout=300s
kubectl apply -f k8s/05-frontend.yaml
kubectl -n booknest rollout status deployment/frontend --timeout=300s
kubectl -n booknest get pods,svc,pvc
```

Альтернатива этим командам: `.\deploy-minikube.ps1` (если запуск сценариев разрешён вашей политикой PowerShell; сначала прочитайте скрипт). При повторной сборке образов с тем же тегом перезапустите соответствующие Deployment через `kubectl -n booknest rollout restart deployment/book-service deployment/borrow-service deployment/frontend`.

Откройте новый терминал и оставьте команду работающей:

```powershell
kubectl -n booknest port-forward svc/frontend 5173:80
```

Открыть http://localhost:5173. API обоих микросервисов доступно через Nginx, поэтому отдельные port-forward для них не нужны. Для Swagger можно запустить отдельные терминалы: `kubectl -n booknest port-forward svc/book-service 8081:8081`, `kubectl -n booknest port-forward svc/borrow-service 8082:8082`. URL: http://localhost:8081/swagger-ui.html и http://localhost:8082/swagger-ui.html.

## 4. Lab 5 — проверить Producer и Consumer

В другом PowerShell, пока frontend port-forward запущен:

```powershell
$book = Invoke-RestMethod -Method Post -Uri http://localhost:5173/api/books -ContentType 'application/json' -Body (@{title='Kafka Demo';author='Lab 5'} | ConvertTo-Json)
$book
$borrow = Invoke-RestMethod -Method Post -Uri http://localhost:5173/api/borrows -ContentType 'application/json' -Body (@{bookId=$book.id;borrowerName='Demo Reader'} | ConvertTo-Json)
$borrow
Start-Sleep -Seconds 5
Invoke-RestMethod -Uri "http://localhost:5173/api/books/$($book.id)"
kubectl -n booknest logs deployment/borrow-service --tail=50
kubectl -n booknest logs deployment/book-service --tail=50
```

Ожидается: у новой книги `checkoutCount: 0` до выдачи и `checkoutCount: 1` после обработки события (если ещё 0, повторить GET через несколько секунд и посмотреть логи). Producer: `Published book-borrowed event ...`; Consumer: `Processed event ... incremented checkout_count ...`.

Посмотреть сам топик и отставание consumer group:

```powershell
kubectl -n booknest exec deployment/kafka -- /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:9092 --list
kubectl -n booknest exec deployment/kafka -- /opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server kafka:9092 --describe --group book-service-checkouts
```

Ожидается топик `library.book-borrowed`, после обработки LAG = 0. Для просмотра сообщений:

```powershell
kubectl -n booknest exec deployment/kafka -- /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server kafka:9092 --topic library.book-borrowed --from-beginning --timeout-ms 5000
```

Таймаут консольного consumer после вывода сообщений ожидаем; он не относится к группе приложения.

### Проверка асинхронности (Consumer выключен, REST всё ещё работает)

```powershell
kubectl -n booknest set env deployment/book-service SPRING_KAFKA_LISTENER_AUTO_STARTUP=false
kubectl -n booknest rollout status deployment/book-service --timeout=300s
```

Создать новую книгу и выдать её (повторить команды выше с новой книгой). Проверить, что счётчик остаётся 0, хотя выдача сохранена. Затем:

```powershell
kubectl -n booknest set env deployment/book-service SPRING_KAFKA_LISTENER_AUTO_STARTUP-
kubectl -n booknest rollout status deployment/book-service --timeout=300s
Start-Sleep -Seconds 5
Invoke-RestMethod -Uri "http://localhost:5173/api/books/$($book.id)"
```

Ожидается 1. Полностью выключать `book-service` до выдачи нельзя: исходный REST-вызов нужен для проверки книги.

## 5. Unit tests

В локальной среде с Java 21 и Maven:

```powershell
mvn -f book-service/pom.xml clean test
mvn -f borrow-service/pom.xml clean test
```

Добавлен тест Consumer на повторную доставку, в существующие тесты BorrowService добавлены проверки создания outbox-события. Здесь Maven, Docker и Minikube недоступны, поэтому команды не были выполнены и результат проверок в реальном кластере не подтверждён.

## 6. GitHub

В исходном архиве указан origin `https://github.com/HarutyunNersesyan/library.git`, ветка master. ZIP не содержит `.git`, чтобы случайно не перезаписать историю репозитория. Перенесите обновлённые файлы в исходную рабочую копию или примените отдельно предоставленный patch (сначала `git apply --check`). В IntelliJ Terminal:

```powershell
git status
git remote -v
git branch --show-current
git add .
git diff --cached --stat
git commit -m "Implement Kubernetes deployment and Kafka messaging"
git push origin master
```

Если текущая ветка другая, используйте её имя вместо master. Не делайте force push. В текущей среде GitHub не разрешается через DNS, поэтому push не выполнен. Не добавляйте реальные пароли и токены в Git.

## 7. Диагностика

```powershell
kubectl -n booknest get pods
kubectl -n booknest get events --sort-by=.metadata.creationTimestamp
kubectl -n booknest describe pod <pod-name>
kubectl -n booknest logs deployment/kafka
kubectl -n booknest logs deployment/book-service
kubectl -n booknest logs deployment/borrow-service
minikube dashboard
```

`ErrImageNeverPull`: проверьте `minikube image ls` и повторите сборку. `CrashLoopBackOff`: посмотрите логи (`--previous`). `Pending`: проверьте PVC, ресурсы и события.

Остановить кластер, сохранив данные: `minikube stop`. Удаление namespace или `minikube delete` уничтожает ресурсы и может удалить данные PVC.
