$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
function Run([scriptblock]$Command) {
    & $Command
    if ($LASTEXITCODE -ne 0) { throw "Command failed: $Command" }
}
Run { minikube start --driver=docker --cpus=4 --memory=6144 }
Run { kubectl config use-context minikube }
Run { minikube image build -t booknest-book-service:v2 ./book-service }
Run { minikube image build -t booknest-borrow-service:v2 ./borrow-service }
Run { minikube image build -t booknest-frontend:v2 ./frontend }
Run { kubectl apply -f k8s/00-namespace.yaml }
Run { kubectl apply -f k8s/01-config.yaml }
Run { kubectl apply -f k8s/02-book-db.yaml -f k8s/02-borrow-db.yaml -f k8s/03-kafka.yaml }
Run { kubectl -n booknest rollout status deployment/book-db --timeout=300s }
Run { kubectl -n booknest rollout status deployment/borrow-db --timeout=300s }
Run { kubectl -n booknest rollout status deployment/kafka --timeout=300s }
Run { kubectl apply -f k8s/04-book-service.yaml -f k8s/04-borrow-service.yaml }
Run { kubectl -n booknest rollout status deployment/book-service --timeout=300s }
Run { kubectl -n booknest rollout status deployment/borrow-service --timeout=300s }
Run { kubectl apply -f k8s/05-frontend.yaml }
Run { kubectl -n booknest rollout status deployment/frontend --timeout=300s }
Run { kubectl -n booknest get pods,svc,pvc }
Write-Host 'Open a new terminal: kubectl -n booknest port-forward svc/frontend 5173:80'
