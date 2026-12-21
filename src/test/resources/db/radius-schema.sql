-- FreeRADIUS 3.0 schema (raddb/mods-config/sql/main/mysql/schema.sql) for HSQLDB, limited to what RadMan maps.
-- Differences from MySQL: "op" is VARCHAR(2), because Hibernate's schema validation rejects CHAR(2) on HSQLDB, and
-- string comparison is case-sensitive. "radhuntgroup" is not part of the stock schema, see README.md.

CREATE TABLE nas (
    id          INTEGER AUTO_INCREMENT PRIMARY KEY,
    nasname     VARCHAR(128) NOT NULL,
    shortname   VARCHAR(32),
    type        VARCHAR(30) DEFAULT 'other',
    ports       INTEGER,
    secret      VARCHAR(60) DEFAULT 'secret' NOT NULL,
    server      VARCHAR(64),
    community   VARCHAR(50),
    description VARCHAR(200) DEFAULT 'RADIUS Client'
);

CREATE TABLE radacct (
    radacctid          BIGINT AUTO_INCREMENT PRIMARY KEY,
    acctsessionid      VARCHAR(64) DEFAULT '' NOT NULL,
    acctuniqueid       VARCHAR(32) DEFAULT '' NOT NULL,
    username           VARCHAR(64) DEFAULT '' NOT NULL,
    realm              VARCHAR(64) DEFAULT '',
    nasipaddress       VARCHAR(15) DEFAULT '' NOT NULL,
    nasportid          VARCHAR(15),
    nasporttype        VARCHAR(32),
    acctstarttime      DATETIME,
    acctupdatetime     DATETIME,
    acctstoptime       DATETIME,
    acctinterval       INTEGER,
    acctsessiontime    INTEGER,
    acctauthentic      VARCHAR(32),
    connectinfo_start  VARCHAR(50),
    connectinfo_stop   VARCHAR(50),
    acctinputoctets    BIGINT,
    acctoutputoctets   BIGINT,
    calledstationid    VARCHAR(50) DEFAULT '' NOT NULL,
    callingstationid   VARCHAR(50) DEFAULT '' NOT NULL,
    acctterminatecause VARCHAR(32) DEFAULT '' NOT NULL,
    servicetype        VARCHAR(32),
    framedprotocol     VARCHAR(32),
    framedipaddress    VARCHAR(15) DEFAULT '' NOT NULL,
    CONSTRAINT acctuniqueid UNIQUE (acctuniqueid)
);

CREATE TABLE radcheck (
    id        INTEGER AUTO_INCREMENT PRIMARY KEY,
    username  VARCHAR(64) DEFAULT '' NOT NULL,
    attribute VARCHAR(64) DEFAULT '' NOT NULL,
    op        VARCHAR(2) DEFAULT '==' NOT NULL,
    value     VARCHAR(253) DEFAULT '' NOT NULL
);

CREATE TABLE radreply (
    id        INTEGER AUTO_INCREMENT PRIMARY KEY,
    username  VARCHAR(64) DEFAULT '' NOT NULL,
    attribute VARCHAR(64) DEFAULT '' NOT NULL,
    op        VARCHAR(2) DEFAULT '=' NOT NULL,
    value     VARCHAR(253) DEFAULT '' NOT NULL
);

CREATE TABLE radgroupcheck (
    id        INTEGER AUTO_INCREMENT PRIMARY KEY,
    groupname VARCHAR(64) DEFAULT '' NOT NULL,
    attribute VARCHAR(64) DEFAULT '' NOT NULL,
    op        VARCHAR(2) DEFAULT '==' NOT NULL,
    value     VARCHAR(253) DEFAULT '' NOT NULL
);

CREATE TABLE radgroupreply (
    id        INTEGER AUTO_INCREMENT PRIMARY KEY,
    groupname VARCHAR(64) DEFAULT '' NOT NULL,
    attribute VARCHAR(64) DEFAULT '' NOT NULL,
    op        VARCHAR(2) DEFAULT '=' NOT NULL,
    value     VARCHAR(253) DEFAULT '' NOT NULL
);

CREATE TABLE radusergroup (
    id        INTEGER AUTO_INCREMENT PRIMARY KEY,
    username  VARCHAR(64) DEFAULT '' NOT NULL,
    groupname VARCHAR(64) DEFAULT '' NOT NULL,
    priority  INTEGER DEFAULT 1 NOT NULL
);

CREATE TABLE radhuntgroup (
    id           INTEGER AUTO_INCREMENT PRIMARY KEY,
    groupname    VARCHAR(64) DEFAULT '' NOT NULL,
    nasipaddress VARCHAR(15) DEFAULT '' NOT NULL,
    nasportid    VARCHAR(15)
);
