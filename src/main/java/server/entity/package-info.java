/**
 * JPA entities mapped to MySQL tables (see {@code gcm_schema.sql}). Hibernate loads them via
 * {@code META-INF/persistence.xml}. Controllers and repositories convert entities to {@code common.*} DTOs
 * before sending over the wire so the client does not depend on JPA.
 */
package server.entity;
