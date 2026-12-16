ARG BASE_IMAGE=qclnexusrp.testbbh.com:4449/ubi10/openjdk-21-runtime:1.24

FROM ${BASE_IMAGE} AS layers
USER 0
WORKDIR /layers
COPY beadle-gui.jar application.jar
RUN java -Djarmode=tools -jar application.jar extract --layers --destination extracted

FROM ${BASE_IMAGE}
LABEL org.opencontainers.image.title="BBH Beadle GUI" \
      org.opencontainers.image.source="http://rdtools.testbbh.com:7990/scm/fb/beadle-gui.git" \
      io.k8s.display-name="BBH Beadle GUI" \
      io.k8s.description="The Beadle interface and system of record: creates and follows production changes with their audit trail" \
      io.openshift.expose-services="8081:http"

USER 0

ENV PKI_PATH=/etc/pki/ca-trust/source/anchors
RUN curl -fk https://qclnexusrp.testbbh.com:8443/repository/BBHTools/bbh/certs/BBH_Primary_CA_2033.pem --output ${PKI_PATH}/BBH_Primary_CA_2033.pem \
 && curl -fk https://qclnexusrp.testbbh.com:8443/repository/BBHTools/bbh/certs/BrownBrothersHarrimanIssuingCA-01.pem --output ${PKI_PATH}/BrownBrothersHarrimanIssuingCA-01.pem \
 && curl -fk https://qclnexusrp.testbbh.com:8443/repository/BBHTools/bbh/certs/QCBBHROOTCA.pem --output ${PKI_PATH}/QCBBHROOTCA.pem \
 && update-ca-trust

WORKDIR /application
RUN mkdir -p /application/data /application/logs && chown 1001:0 /application/data /application/logs && chmod 0775 /application/data /application/logs
COPY --from=layers --chown=1001:0 /layers/extracted/dependencies/ ./
COPY --from=layers --chown=1001:0 /layers/extracted/spring-boot-loader/ ./
COPY --from=layers --chown=1001:0 /layers/extracted/snapshot-dependencies/ ./
COPY --from=layers --chown=1001:0 /layers/extracted/application/ ./

ENV BEADLE_DATA_DIR=/application/data \
    LOG_PATH=/application/logs \
    PORT=8081

USER 1001
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "application.jar"]
