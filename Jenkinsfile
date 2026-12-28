// Declarative Jenkins pipeline for aegispay-platform-sdk.
// Free self-hosted Jenkins (MIT) + optional SonarQube Community Build (LGPLv3).
// Runs PR / merge-candidate verification only; native image build is intentionally disabled.
//
// Expected Jenkins Global Tools (optional if pre-installed on agent PATH):
//   - jdk-25 (Eclipse Temurin 25)
//   - maven-3.9 (Maven 3.9+)
// Optional SonarQube setup:
//   - Define env SONAR_HOST_URL (e.g. http://sonarqube:9000) and Secret Text credential 'sonar-token'.
//   - Note: SonarQube Community Build analyzes the default branch; PR decoration requires Developer Edition.

pipeline {
  agent any

  options {
    timestamps()
    disableConcurrentBuilds()
    buildDiscarder(logRotator(numToKeepStr: '20'))
    timeout(time: 25, unit: 'MINUTES')
  }

  parameters {
    booleanParam(name: 'RUN_SONAR', defaultValue: true, description: 'Run SonarQube scan when SONAR_HOST_URL is configured')
  }

  environment {
    MAVEN_OPTS = '-Xmx1536m'
    QUARKUS_NATIVE_ENABLED = 'false'
    SONAR_PROJECT_KEY = 'aegispay-platform-sdk'
  }

  stages {
    stage('Checkout') {
      steps {
        checkout scm
      }
    }

    stage('YAML Syntax Check') {
      steps {
        sh '''
python3 - <<'PY'
import os, sys, yaml
skip_dirs = {".git", "node_modules", "target", "templates"}
errors = []
checked = 0
for root, dirs, files in os.walk("."):
    dirs[:] = [d for d in dirs if d not in skip_dirs]
    for fname in sorted(files):
        if fname.endswith((".yml", ".yaml")):
            path = os.path.join(root, fname)
            checked += 1
            try:
                with open(path, "r", encoding="utf-8") as fh:
                    list(yaml.safe_load_all(fh))
            except yaml.YAMLError as exc:
                errors.append(f"{path}: {exc}")
print(f"Checked {checked} YAML file(s).")
if errors:
    print("\\n".join(errors))
    sys.exit(1)
PY
'''
      }
    }

    stage('Contract Lint') {
      steps {
        sh '''
          if command -v buf >/dev/null 2>&1; then
            buf lint platform-contracts/proto
          else
            echo "buf CLI not installed on agent; skipping proto lint (enforced in GitHub Actions)."
          fi
        '''
      }
    }

    stage('Build & Merge Tests (JVM Only)') {
      steps {
        sh 'mvn -B -ntp -Dquarkus.native.enabled=false clean install'
      }
    }

    stage('SonarQube Analysis') {
      when {
        allOf {
          expression { params.RUN_SONAR }
          expression { env.SONAR_HOST_URL?.trim() }
        }
      }
      steps {
        withCredentials([string(credentialsId: 'sonar-token', variable: 'SONAR_TOKEN')]) {
          sh '''
            mvn -B -ntp org.sonarsource.scanner.maven:sonar-maven-plugin:sonar \
              -Dsonar.projectKey="${SONAR_PROJECT_KEY}" \
              -Dsonar.host.url="${SONAR_HOST_URL}" \
              -Dsonar.token="${SONAR_TOKEN}"
          '''
        }
      }
    }
  }

  post {
    always {
      junit allowEmptyResults: true, testResults: '**/target/surefire-reports/*.xml,**/target/failsafe-reports/*.xml'
    }
    failure {
      echo 'Merge verification failed — do not merge until tests and checks pass.'
    }
  }
}
