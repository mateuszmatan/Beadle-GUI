--liquibase formatted sql

--changeset beadle:008-template-support-approver dbms:oracle,h2
ALTER TABLE BEADLE_CHANGE_PROFILE DROP COLUMN SUPPORT_APPROVER;
--rollback ALTER TABLE BEADLE_CHANGE_PROFILE ADD SUPPORT_APPROVER VARCHAR2(200);
