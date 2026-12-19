set -a
source .env.local
set +a

export SPRING_MAIL_HOST=smtp.gmail.com
export SPRING_MAIL_PORT=587
export SPRING_MAIL_PROPERTIES_MAIL_SMTP_AUTH=true
export SPRING_MAIL_PROPERTIES_MAIL_SMTP_STARTTLS_ENABLE=true
export RAFIQ_AUTH_SIGNUP_MAIL_FROM="Rafiq Verification <$SPRING_MAIL_USERNAME>"

./mvnw spring-boot:run
