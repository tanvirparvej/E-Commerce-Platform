pipeline {
    agent any

    tools {
        maven 'Maven-3.9'
        jdk 'JDK-21'
    }

    environment {
        REMOTE_HOST = 'tanvir@192.168.0.200'
        REMOTE_DIR  = '/home/tanvir/ecommerce-apps'
        IMAGE_TAG   = "${env.BUILD_NUMBER}"
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
            }
        }

        stage('Backend Unit & WebMvc Tests') {
            steps {
                sh 'mvn -B test -T 1C'
            }
        }

        stage('Frontend Build & Unit Tests') {
            steps {
                dir('frontend/ecommerce-ui') {
                    sh 'npm ci'
                    sh 'npx ng test --watch=false'
                    sh 'npm run build'
                }
            }
        }

        stage('Package Artifacts') {
            steps {
                sh 'mvn -B package -DskipTests -T 1C'
            }
        }

        stage('Docker Build & Trivy Scan') {
            steps {
                sh 'docker compose -f docker-compose.apps.yml build'
                sh '''
                    if command -v trivy >/dev/null 2>&1; then
                        for img in $(docker compose -f docker-compose.apps.yml config --images); do
                            trivy image --exit-code 0 --severity HIGH,CRITICAL "$img" || true
                        done
                    else
                        echo "Trivy not installed on Jenkins agent; skipping image scan."
                    fi
                '''
            }
        }

        stage('Deploy to 192.168.0.200') {
            when {
                branch 'main'
            }
            steps {
                sh """
                    ssh -o StrictHostKeyChecking=no ${REMOTE_HOST} "mkdir -p ${REMOTE_DIR}"
                    scp docker-compose.apps.yml ${REMOTE_HOST}:${REMOTE_DIR}/
                    ssh ${REMOTE_HOST} "cd ${REMOTE_DIR} && docker compose -f docker-compose.apps.yml up -d --remove-orphans"
                """
            }
        }
    }

    post {
        always {
            junit allowEmptyResults: true, testResults: '**/target/surefire-reports/*.xml'
        }
    }
}
