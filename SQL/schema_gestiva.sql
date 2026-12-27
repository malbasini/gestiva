-- MySQL dump 10.13  Distrib 8.0.46, for macos15 (arm64)
--
-- Host: localhost    Database: gestiva_test_3
-- ------------------------------------------------------
-- Server version	8.0.46

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Table structure for table `account`
--

DROP TABLE IF EXISTS `account`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `account` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint DEFAULT NULL,
  `code` varchar(30) NOT NULL,
  `name` varchar(180) NOT NULL,
  `account_type` varchar(30) NOT NULL,
  `nature` varchar(10) NOT NULL,
  `parent_id` bigint DEFAULT NULL,
  `level_no` int NOT NULL,
  `leaf_account` bit(1) NOT NULL,
  `system_account` bit(1) NOT NULL,
  `active` bit(1) NOT NULL,
  `description` varchar(500) DEFAULT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_account_tenant_company_code` (`tenant_id`,(coalesce(`company_id`,0)),`code`),
  UNIQUE KEY `uk_account_scope_id` (`tenant_id`,`company_id`,`id`),
  KEY `idx_account_tenant_type` (`tenant_id`,`account_type`),
  KEY `idx_account_tenant_active` (`tenant_id`,`active`)
) ENGINE=InnoDB AUTO_INCREMENT=210 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `account`
--

LOCK TABLES `account` WRITE;
/*!40000 ALTER TABLE `account` DISABLE KEYS */;
/*!40000 ALTER TABLE `account` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `accounting_entry`
--

DROP TABLE IF EXISTS `accounting_entry`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `accounting_entry` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `entry_number` varchar(50) NOT NULL,
  `entry_date` date NOT NULL,
  `causal_code` varchar(40) NOT NULL,
  `description` varchar(500) NOT NULL,
  `reference_type` varchar(40) DEFAULT NULL,
  `reference_id` bigint DEFAULT NULL,
  `currency_code` varchar(3) NOT NULL,
  `total_amount` decimal(15,2) NOT NULL,
  `notes` varchar(1000) DEFAULT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_accounting_entry_tenant_number` (`tenant_id`,`entry_number`),
  KEY `idx_accounting_entry_tenant_date` (`tenant_id`,`entry_date`),
  KEY `idx_accounting_entry_tenant_causal` (`tenant_id`,`causal_code`),
  KEY `idx_accounting_entry_tenant_ref` (`tenant_id`,`reference_type`,`reference_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `accounting_entry`
--

LOCK TABLES `accounting_entry` WRITE;
/*!40000 ALTER TABLE `accounting_entry` DISABLE KEYS */;
/*!40000 ALTER TABLE `accounting_entry` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `accounting_entry_line`
--

DROP TABLE IF EXISTS `accounting_entry_line`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `accounting_entry_line` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `accounting_entry_id` bigint NOT NULL,
  `line_no` int NOT NULL,
  `line_type` varchar(20) NOT NULL,
  `description` varchar(500) NOT NULL,
  `amount` decimal(15,2) NOT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_accounting_entry_line_tenant_entry` (`tenant_id`,`accounting_entry_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `accounting_entry_line`
--

LOCK TABLES `accounting_entry_line` WRITE;
/*!40000 ALTER TABLE `accounting_entry_line` DISABLE KEYS */;
/*!40000 ALTER TABLE `accounting_entry_line` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `accounting_period`
--

DROP TABLE IF EXISTS `accounting_period`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `accounting_period` (
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `month_start` date NOT NULL,
  `closed` tinyint(1) NOT NULL DEFAULT '0',
  PRIMARY KEY (`tenant_id`,`company_id`,`month_start`),
  CONSTRAINT `fk_accounting_period_company` FOREIGN KEY (`tenant_id`, `company_id`) REFERENCES `company` (`tenant_id`, `id`),
  CONSTRAINT `chk_accounting_period_month` CHECK ((dayofmonth(`month_start`) = 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `accounting_period`
--

LOCK TABLES `accounting_period` WRITE;
/*!40000 ALTER TABLE `accounting_period` DISABLE KEYS */;
/*!40000 ALTER TABLE `accounting_period` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `accounting_period_event`
--

DROP TABLE IF EXISTS `accounting_period_event`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `accounting_period_event` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `month_start` date NOT NULL,
  `closed` tinyint(1) NOT NULL,
  `actor_user_id` bigint NOT NULL,
  `actor_name` varchar(255) NOT NULL,
  `reason` varchar(500) NOT NULL,
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_accounting_period_event_month` (`tenant_id`,`company_id`,`month_start`,`id`),
  CONSTRAINT `fk_accounting_period_event_month` FOREIGN KEY (`tenant_id`, `company_id`, `month_start`) REFERENCES `accounting_period` (`tenant_id`, `company_id`, `month_start`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `accounting_period_event`
--

LOCK TABLES `accounting_period_event` WRITE;
/*!40000 ALTER TABLE `accounting_period_event` DISABLE KEYS */;
/*!40000 ALTER TABLE `accounting_period_event` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `ai_conversation_log`
--

DROP TABLE IF EXISTS `ai_conversation_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ai_conversation_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `prompt_text` tinytext NOT NULL,
  `response_text` longtext,
  `scope_type` varchar(30) NOT NULL,
  `action_type` varchar(30) DEFAULT NULL,
  `confirmed_by_user` bit(1) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_at` datetime NOT NULL,
  PRIMARY KEY (`id`),
  KEY `fk_ai_log_tenant` (`tenant_id`),
  KEY `fk_ai_log_user` (`user_id`),
  CONSTRAINT `fk_ai_log_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenant` (`id`),
  CONSTRAINT `fk_ai_log_user` FOREIGN KEY (`user_id`) REFERENCES `app_user` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `ai_conversation_log`
--

LOCK TABLES `ai_conversation_log` WRITE;
/*!40000 ALTER TABLE `ai_conversation_log` DISABLE KEYS */;
/*!40000 ALTER TABLE `ai_conversation_log` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `app_user`
--

DROP TABLE IF EXISTS `app_user`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `app_user` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `first_name` varchar(120) NOT NULL,
  `last_name` varchar(120) NOT NULL,
  `email` varchar(180) NOT NULL,
  `password_hash` varchar(255) NOT NULL,
  `status` varchar(30) NOT NULL,
  `admin` bit(1) NOT NULL,
  `locale_code` varchar(10) DEFAULT NULL,
  `created_at` datetime NOT NULL,
  `updated_at` datetime NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_app_user_tenant_email` (`tenant_id`,`email`),
  UNIQUE KEY `uc_5bc5805bdb9f459160ff9129f` (`tenant_id`,`email`),
  UNIQUE KEY `UKr06tbvime3j5yvmuu9b8djaaw` (`tenant_id`,`email`),
  CONSTRAINT `fk_app_user_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenant` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `app_user`
--

LOCK TABLES `app_user` WRITE;
/*!40000 ALTER TABLE `app_user` DISABLE KEYS */;
/*!40000 ALTER TABLE `app_user` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `attachment`
--

DROP TABLE IF EXISTS `attachment`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `attachment` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `tenant_id` bigint NOT NULL,
  `content_type` varchar(120) NOT NULL,
  `entity_id` bigint NOT NULL,
  `entity_name` varchar(80) NOT NULL,
  `file_name` varchar(255) NOT NULL,
  `size_bytes` bigint NOT NULL,
  `storage_path` varchar(500) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `attachment`
--

LOCK TABLES `attachment` WRITE;
/*!40000 ALTER TABLE `attachment` DISABLE KEYS */;
/*!40000 ALTER TABLE `attachment` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `audit_log`
--

DROP TABLE IF EXISTS `audit_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `audit_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `user_id` bigint DEFAULT NULL,
  `entity_name` varchar(100) NOT NULL,
  `entity_id` bigint NOT NULL,
  `action_code` varchar(30) NOT NULL,
  `old_value_json` tinytext,
  `new_value_json` tinytext,
  `created_at` datetime NOT NULL,
  `updated_at` datetime NOT NULL,
  PRIMARY KEY (`id`),
  KEY `fk_audit_user` (`user_id`),
  KEY `idx_audit_tenant_entity` (`tenant_id`,`entity_name`,`entity_id`),
  KEY `idx_audit_tenant_created` (`tenant_id`,`created_at`),
  CONSTRAINT `fk_audit_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenant` (`id`),
  CONSTRAINT `fk_audit_user` FOREIGN KEY (`user_id`) REFERENCES `app_user` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `audit_log`
--

LOCK TABLES `audit_log` WRITE;
/*!40000 ALTER TABLE `audit_log` DISABLE KEYS */;
/*!40000 ALTER TABLE `audit_log` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `bank_statement_line`
--

DROP TABLE IF EXISTS `bank_statement_line`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `bank_statement_line` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `account_id` bigint NOT NULL,
  `external_id` varchar(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `booking_date` date NOT NULL,
  `amount` decimal(15,2) NOT NULL,
  `bank_reference` varchar(100) NOT NULL,
  `description` varchar(500) NOT NULL,
  `imported_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `journal_line_id` bigint DEFAULT NULL,
  `reconciled_at` timestamp NULL DEFAULT NULL,
  `reconciled_by` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_bank_statement_external` (`tenant_id`,`company_id`,`account_id`,`external_id`),
  UNIQUE KEY `uk_bank_statement_journal_line` (`journal_line_id`),
  KEY `idx_bank_statement_date` (`tenant_id`,`company_id`,`account_id`,`booking_date`,`id`),
  KEY `idx_bank_statement_company` (`tenant_id`,`company_id`),
  KEY `fk_bank_statement_account` (`account_id`),
  CONSTRAINT `fk_bank_statement_account` FOREIGN KEY (`account_id`) REFERENCES `account` (`id`),
  CONSTRAINT `fk_bank_statement_company` FOREIGN KEY (`tenant_id`, `company_id`) REFERENCES `company` (`tenant_id`, `id`),
  CONSTRAINT `fk_bank_statement_journal_line` FOREIGN KEY (`journal_line_id`) REFERENCES `journal_entry_line` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `bank_statement_line`
--

LOCK TABLES `bank_statement_line` WRITE;
/*!40000 ALTER TABLE `bank_statement_line` DISABLE KEYS */;
/*!40000 ALTER TABLE `bank_statement_line` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `billing_order`
--

DROP TABLE IF EXISTS `billing_order`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `billing_order` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `plan_code` varchar(50) NOT NULL,
  `provider` varchar(30) NOT NULL,
  `provider_order_id` varchar(120) DEFAULT NULL,
  `status` varchar(30) NOT NULL,
  `amount` decimal(15,2) NOT NULL,
  `currency_code` varchar(10) NOT NULL,
  `approval_url` varchar(1000) DEFAULT NULL,
  `provider_payer_id` varchar(120) DEFAULT NULL,
  `created_at` datetime NOT NULL,
  `updated_at` datetime NOT NULL,
  `completed_at` datetime DEFAULT NULL,
  `raw_payload` longtext,
  PRIMARY KEY (`id`),
  KEY `idx_billing_order_tenant` (`tenant_id`),
  KEY `idx_billing_order_provider_order` (`provider_order_id`),
  KEY `idx_billing_order_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `billing_order`
--

LOCK TABLES `billing_order` WRITE;
/*!40000 ALTER TABLE `billing_order` DISABLE KEYS */;
/*!40000 ALTER TABLE `billing_order` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `company`
--

DROP TABLE IF EXISTS `company`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `company` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `code` varchar(30) NOT NULL,
  `legal_name` varchar(180) NOT NULL,
  `trade_name` varchar(180) DEFAULT NULL,
  `vat_number` varchar(30) DEFAULT NULL,
  `tax_code` varchar(30) DEFAULT NULL,
  `email` varchar(180) DEFAULT NULL,
  `phone` varchar(50) DEFAULT NULL,
  `website` varchar(255) DEFAULT NULL,
  `address_line_1` varchar(255) DEFAULT NULL,
  `postal_code` varchar(30) DEFAULT NULL,
  `city` varchar(120) DEFAULT NULL,
  `province` varchar(10) DEFAULT NULL,
  `country_code` varchar(2) NOT NULL,
  `currency_code` varchar(3) NOT NULL,
  `locale_code` varchar(10) NOT NULL,
  `active` tinyint(1) NOT NULL DEFAULT '1',
  `created_at` datetime NOT NULL,
  `updated_at` datetime NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_company_tenant_code` (`tenant_id`,`code`),
  UNIQUE KEY `uk_company_tenant_id` (`tenant_id`,`id`),
  KEY `idx_company_tenant_active` (`tenant_id`,`active`),
  CONSTRAINT `fk_company_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenant` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `company`
--

LOCK TABLES `company` WRITE;
/*!40000 ALTER TABLE `company` DISABLE KEYS */;
/*!40000 ALTER TABLE `company` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `company_profile`
--

DROP TABLE IF EXISTS `company_profile`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `company_profile` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `currency_code` varchar(3) DEFAULT NULL,
  `email` varchar(180) DEFAULT NULL,
  `legal_name` varchar(180) NOT NULL,
  `locale_code` varchar(10) DEFAULT NULL,
  `phone` varchar(50) DEFAULT NULL,
  `tax_code` varchar(30) DEFAULT NULL,
  `trade_name` varchar(180) DEFAULT NULL,
  `vat_number` varchar(30) DEFAULT NULL,
  `website` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_company_profile_tenant_company` (`tenant_id`,`company_id`),
  KEY `fk_company_profile_company` (`company_id`),
  CONSTRAINT `fk_company_profile_company` FOREIGN KEY (`company_id`) REFERENCES `company` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `company_profile`
--

LOCK TABLES `company_profile` WRITE;
/*!40000 ALTER TABLE `company_profile` DISABLE KEYS */;
/*!40000 ALTER TABLE `company_profile` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `company_settings`
--

DROP TABLE IF EXISTS `company_settings`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `company_settings` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `trade_name` varchar(180) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `vat_number` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `tax_code` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `email` varchar(180) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `phone` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `website` varchar(180) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `address_line_1` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `postal_code` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `city` varchar(120) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `province` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `country_code` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `default_vat_pct` decimal(5,2) DEFAULT NULL,
  `default_customer_due_days` int DEFAULT NULL,
  `default_supplier_due_days` int DEFAULT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime(6) NOT NULL,
  `company_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_company_settings_company` (`company_id`),
  CONSTRAINT `fk_company_settings_company` FOREIGN KEY (`company_id`) REFERENCES `company` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `company_settings`
--

LOCK TABLES `company_settings` WRITE;
/*!40000 ALTER TABLE `company_settings` DISABLE KEYS */;
/*!40000 ALTER TABLE `company_settings` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `contact_person`
--

DROP TABLE IF EXISTS `contact_person`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `contact_person` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `tenant_id` bigint NOT NULL,
  `customer_id` bigint DEFAULT NULL,
  `email` varchar(180) DEFAULT NULL,
  `first_name` varchar(120) NOT NULL,
  `last_name` varchar(120) NOT NULL,
  `phone` varchar(50) DEFAULT NULL,
  `role_title` varchar(120) DEFAULT NULL,
  `supplier_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `contact_person`
--

LOCK TABLES `contact_person` WRITE;
/*!40000 ALTER TABLE `contact_person` DISABLE KEYS */;
/*!40000 ALTER TABLE `contact_person` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `credit_note`
--

DROP TABLE IF EXISTS `credit_note`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `credit_note` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `credit_note_type` varchar(20) NOT NULL,
  `credit_note_number` varchar(50) NOT NULL,
  `credit_note_date` date NOT NULL,
  `original_invoice_id` bigint NOT NULL,
  `party_id` bigint NOT NULL,
  `status` varchar(30) NOT NULL,
  `currency_code` varchar(3) NOT NULL,
  `reason` varchar(500) NOT NULL,
  `notes` varchar(1000) DEFAULT NULL,
  `subtotal_amount` decimal(15,2) NOT NULL,
  `tax_amount` decimal(15,2) NOT NULL,
  `total_amount` decimal(15,2) NOT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_credit_note_tenant_company_id` (`tenant_id`,`company_id`,`id`),
  UNIQUE KEY `uk_credit_note_company_type_number` (`tenant_id`,`company_id`,`credit_note_type`,`credit_note_number`),
  UNIQUE KEY `uk_cn_scope_origin_type_id` (`tenant_id`,`company_id`,`original_invoice_id`,`credit_note_type`,`id`),
  KEY `idx_credit_note_original_invoice` (`tenant_id`,`company_id`,`credit_note_type`,`original_invoice_id`),
  KEY `idx_credit_note_company_date` (`tenant_id`,`company_id`,`credit_note_date`),
  KEY `idx_credit_note_company_status` (`tenant_id`,`company_id`,`status`),
  KEY `idx_credit_note_company_party` (`tenant_id`,`company_id`,`credit_note_type`,`party_id`),
  CONSTRAINT `chk_credit_note_amounts` CHECK (((`subtotal_amount` >= 0) and (`tax_amount` >= 0) and (`total_amount` >= 0) and (`total_amount` = (`subtotal_amount` + `tax_amount`)))),
  CONSTRAINT `chk_credit_note_type` CHECK ((`credit_note_type` in (_utf8mb4'SUPPLIER',_utf8mb4'CUSTOMER')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `credit_note`
--

LOCK TABLES `credit_note` WRITE;
/*!40000 ALTER TABLE `credit_note` DISABLE KEYS */;
/*!40000 ALTER TABLE `credit_note` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `credit_note_financial_position`
--

DROP TABLE IF EXISTS `credit_note_financial_position`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `credit_note_financial_position` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `credit_note_id` bigint NOT NULL,
  `position_type` varchar(20) NOT NULL,
  `currency_code` varchar(3) NOT NULL,
  `original_amount` decimal(15,2) NOT NULL,
  `compensated_amount` decimal(15,2) NOT NULL DEFAULT '0.00',
  `refunded_amount` decimal(15,2) NOT NULL DEFAULT '0.00',
  `available_amount` decimal(15,2) NOT NULL,
  `status` varchar(30) NOT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_credit_note_position_company_note` (`tenant_id`,`company_id`,`credit_note_id`),
  UNIQUE KEY `uk_credit_note_position_company_id` (`tenant_id`,`company_id`,`id`),
  KEY `idx_credit_note_position_company_status` (`tenant_id`,`company_id`,`position_type`,`status`),
  CONSTRAINT `fk_credit_note_position_note` FOREIGN KEY (`tenant_id`, `company_id`, `credit_note_id`) REFERENCES `credit_note` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `chk_credit_note_position_amounts` CHECK (((`original_amount` > 0) and (`compensated_amount` >= 0) and (`refunded_amount` >= 0) and (`available_amount` >= 0) and ((`compensated_amount` + `refunded_amount`) <= `original_amount`) and (`available_amount` = ((`original_amount` - `compensated_amount`) - `refunded_amount`)))),
  CONSTRAINT `chk_credit_note_position_status` CHECK ((`status` in (_utf8mb4'OPEN',_utf8mb4'PARTIALLY_SETTLED',_utf8mb4'SETTLED'))),
  CONSTRAINT `chk_credit_note_position_status_amount` CHECK ((((`status` = _utf8mb4'OPEN') and (`available_amount` = `original_amount`)) or ((`status` = _utf8mb4'PARTIALLY_SETTLED') and (`available_amount` > 0) and (`available_amount` < `original_amount`)) or ((`status` = _utf8mb4'SETTLED') and (`available_amount` = 0)))),
  CONSTRAINT `chk_credit_note_position_type` CHECK ((`position_type` in (_utf8mb4'SUPPLIER',_utf8mb4'CUSTOMER')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `credit_note_financial_position`
--

LOCK TABLES `credit_note_financial_position` WRITE;
/*!40000 ALTER TABLE `credit_note_financial_position` DISABLE KEYS */;
/*!40000 ALTER TABLE `credit_note_financial_position` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `credit_note_line`
--

DROP TABLE IF EXISTS `credit_note_line`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `credit_note_line` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `credit_note_id` bigint NOT NULL,
  `original_invoice_line_id` bigint DEFAULT NULL,
  `line_no` int NOT NULL,
  `item_id` bigint DEFAULT NULL,
  `description` varchar(500) NOT NULL,
  `quantity` decimal(15,3) DEFAULT NULL,
  `unit_of_measure` varchar(20) DEFAULT NULL,
  `uom_id` bigint DEFAULT NULL,
  `uom_code` varchar(20) DEFAULT NULL,
  `base_uom_code` varchar(20) DEFAULT NULL,
  `conversion_factor` decimal(19,6) DEFAULT NULL,
  `unit_price` decimal(15,2) DEFAULT NULL,
  `discount_pct` decimal(7,2) DEFAULT NULL,
  `tax_pct` decimal(7,2) NOT NULL,
  `line_subtotal` decimal(15,2) NOT NULL,
  `tax_amount` decimal(15,2) NOT NULL,
  `line_total` decimal(15,2) NOT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_credit_note_line_number` (`tenant_id`,`company_id`,`credit_note_id`,`line_no`),
  KEY `idx_credit_note_line_header` (`tenant_id`,`company_id`,`credit_note_id`),
  KEY `idx_credit_note_line_original` (`tenant_id`,`company_id`,`original_invoice_line_id`),
  CONSTRAINT `fk_credit_note_line_header` FOREIGN KEY (`tenant_id`, `company_id`, `credit_note_id`) REFERENCES `credit_note` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `chk_credit_note_line_amounts` CHECK ((((`quantity` is null) or (`quantity` > 0)) and (`tax_pct` >= 0) and (`line_subtotal` >= 0) and (`tax_amount` >= 0) and (`line_total` >= 0) and (`line_total` = (`line_subtotal` + `tax_amount`))))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `credit_note_line`
--

LOCK TABLES `credit_note_line` WRITE;
/*!40000 ALTER TABLE `credit_note_line` DISABLE KEYS */;
/*!40000 ALTER TABLE `credit_note_line` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `crm_activity`
--

DROP TABLE IF EXISTS `crm_activity`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `crm_activity` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `tenant_id` bigint NOT NULL,
  `assigned_user_id` bigint DEFAULT NULL,
  `customer_id` bigint DEFAULT NULL,
  `due_at` datetime(6) DEFAULT NULL,
  `lead_id` bigint DEFAULT NULL,
  `notes` longtext,
  `opportunity_id` bigint DEFAULT NULL,
  `status` varchar(30) NOT NULL,
  `subject` varchar(200) NOT NULL,
  `type` varchar(40) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `crm_activity`
--

LOCK TABLES `crm_activity` WRITE;
/*!40000 ALTER TABLE `crm_activity` DISABLE KEYS */;
/*!40000 ALTER TABLE `crm_activity` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `crm_lead`
--

DROP TABLE IF EXISTS `crm_lead`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `crm_lead` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `tenant_id` bigint NOT NULL,
  `assigned_to` varchar(80) DEFAULT NULL,
  `company_name` varchar(180) NOT NULL,
  `contact_name` varchar(120) DEFAULT NULL,
  `email` varchar(180) DEFAULT NULL,
  `estimated_value` decimal(15,2) DEFAULT NULL,
  `expected_close_date` date DEFAULT NULL,
  `phone` varchar(50) DEFAULT NULL,
  `source` varchar(40) NOT NULL,
  `status` varchar(40) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `crm_lead`
--

LOCK TABLES `crm_lead` WRITE;
/*!40000 ALTER TABLE `crm_lead` DISABLE KEYS */;
/*!40000 ALTER TABLE `crm_lead` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `crm_note`
--

DROP TABLE IF EXISTS `crm_note`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `crm_note` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `tenant_id` bigint NOT NULL,
  `author_user_id` bigint NOT NULL,
  `content` tinytext NOT NULL,
  `customer_id` bigint DEFAULT NULL,
  `lead_id` bigint DEFAULT NULL,
  `opportunity_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `crm_note`
--

LOCK TABLES `crm_note` WRITE;
/*!40000 ALTER TABLE `crm_note` DISABLE KEYS */;
/*!40000 ALTER TABLE `crm_note` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `customer`
--

DROP TABLE IF EXISTS `customer`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `customer` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `name` varchar(180) NOT NULL,
  `vat_number` varchar(30) DEFAULT NULL,
  `tax_code` varchar(30) DEFAULT NULL,
  `email` varchar(180) DEFAULT NULL,
  `phone` varchar(50) DEFAULT NULL,
  `type` varchar(30) DEFAULT NULL,
  `status` varchar(30) DEFAULT NULL,
  `created_at` datetime NOT NULL,
  `updated_at` datetime NOT NULL,
  `address_line_1` varchar(2000) DEFAULT NULL,
  `city` varchar(300) DEFAULT NULL,
  `postal_code` varchar(100) DEFAULT NULL,
  `country_code` varchar(20) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_customer_tenant_name` (`tenant_id`,`name`),
  CONSTRAINT `fk_customer_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenant` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `customer`
--

LOCK TABLES `customer` WRITE;
/*!40000 ALTER TABLE `customer` DISABLE KEYS */;
/*!40000 ALTER TABLE `customer` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `customer_credit_note_compensation`
--

DROP TABLE IF EXISTS `customer_credit_note_compensation`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `customer_credit_note_compensation` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `credit_note_financial_position_id` bigint NOT NULL,
  `payment_due_id` bigint NOT NULL,
  `operation_key` varchar(100) NOT NULL,
  `compensation_date` date NOT NULL,
  `amount` decimal(15,2) NOT NULL,
  `notes` varchar(1000) DEFAULT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_ccn_compensation_operation` (`tenant_id`,`company_id`,`operation_key`),
  KEY `idx_ccn_compensation_position` (`tenant_id`,`company_id`,`credit_note_financial_position_id`),
  KEY `idx_ccn_compensation_due` (`tenant_id`,`company_id`,`payment_due_id`),
  KEY `idx_ccn_compensation_date` (`tenant_id`,`company_id`,`compensation_date`),
  CONSTRAINT `fk_ccn_compensation_due` FOREIGN KEY (`tenant_id`, `company_id`, `payment_due_id`) REFERENCES `payment_due` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `fk_ccn_compensation_position` FOREIGN KEY (`tenant_id`, `company_id`, `credit_note_financial_position_id`) REFERENCES `credit_note_financial_position` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `chk_ccn_compensation_amount` CHECK ((`amount` > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `customer_credit_note_compensation`
--

LOCK TABLES `customer_credit_note_compensation` WRITE;
/*!40000 ALTER TABLE `customer_credit_note_compensation` DISABLE KEYS */;
/*!40000 ALTER TABLE `customer_credit_note_compensation` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `delivery_note`
--

DROP TABLE IF EXISTS `delivery_note`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `delivery_note` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `sales_order_id` bigint NOT NULL,
  `customer_id` bigint NOT NULL,
  `ddt_number` varchar(50) NOT NULL,
  `ddt_date` date NOT NULL,
  `status` varchar(30) NOT NULL,
  `transport_reason` varchar(120) DEFAULT NULL,
  `carriage_condition` varchar(120) DEFAULT NULL,
  `carrier_name` varchar(180) DEFAULT NULL,
  `currency_code` varchar(10) NOT NULL,
  `subtotal_amount` decimal(15,2) NOT NULL,
  `tax_amount` decimal(15,2) NOT NULL,
  `total_amount` decimal(15,2) NOT NULL,
  `notes` varchar(2000) DEFAULT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  `warehouse_id` bigint DEFAULT NULL,
  `location_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_delivery_note_tenant_company_number` (`tenant_id`,`company_id`,`ddt_number`),
  KEY `idx_delivery_note_tenant` (`tenant_id`),
  KEY `idx_delivery_note_sales_order` (`tenant_id`,`sales_order_id`),
  KEY `idx_delivery_note_customer` (`tenant_id`,`customer_id`),
  KEY `idx_delivery_note_date` (`tenant_id`,`ddt_date`),
  KEY `idx_delivery_note_company_date` (`tenant_id`,`company_id`,`ddt_date`),
  KEY `idx_delivery_note_company_sales_order` (`tenant_id`,`company_id`,`sales_order_id`),
  KEY `idx_delivery_note_company_customer` (`tenant_id`,`company_id`,`customer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `delivery_note`
--

LOCK TABLES `delivery_note` WRITE;
/*!40000 ALTER TABLE `delivery_note` DISABLE KEYS */;
/*!40000 ALTER TABLE `delivery_note` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `delivery_note_line`
--

DROP TABLE IF EXISTS `delivery_note_line`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `delivery_note_line` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `delivery_note_id` bigint NOT NULL,
  `sales_order_line_id` bigint DEFAULT NULL,
  `line_no` int NOT NULL,
  `description` varchar(255) NOT NULL,
  `quantity` decimal(15,3) NOT NULL,
  `unit_of_measure` varchar(20) DEFAULT NULL,
  `unit_price` decimal(15,2) NOT NULL,
  `discount_pct` decimal(7,2) NOT NULL,
  `tax_pct` decimal(7,2) NOT NULL,
  `tax_amount` decimal(15,2) NOT NULL,
  `line_total` decimal(15,2) NOT NULL,
  `item_id` bigint DEFAULT NULL,
  `uom_id` bigint DEFAULT NULL,
  `base_uom_code` varchar(20) DEFAULT NULL,
  `conversion_factor` decimal(19,6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_delivery_note_line_note` (`tenant_id`,`delivery_note_id`),
  KEY `idx_delivery_note_line_item` (`tenant_id`,`item_id`),
  KEY `FK4fjlrvqba0f3g072eubjtba8j` (`delivery_note_id`),
  KEY `idx_delivery_note_line_company_note` (`tenant_id`,`company_id`,`delivery_note_id`),
  KEY `idx_delivery_note_line_company_item` (`tenant_id`,`company_id`,`item_id`),
  CONSTRAINT `FK4fjlrvqba0f3g072eubjtba8j` FOREIGN KEY (`delivery_note_id`) REFERENCES `delivery_note` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `delivery_note_line`
--

LOCK TABLES `delivery_note_line` WRITE;
/*!40000 ALTER TABLE `delivery_note_line` DISABLE KEYS */;
/*!40000 ALTER TABLE `delivery_note_line` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `delivery_note_line_lot`
--

DROP TABLE IF EXISTS `delivery_note_line_lot`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `delivery_note_line_lot` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `delivery_note_line_id` bigint NOT NULL,
  `item_id` bigint NOT NULL,
  `lot_id` bigint NOT NULL,
  `quantity` decimal(15,3) NOT NULL,
  `movement_id` bigint DEFAULT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_ddt_line_lot` (`delivery_note_line_id`,`lot_id`),
  UNIQUE KEY `uk_ddt_line_lot_movement` (`movement_id`),
  KEY `idx_ddt_line_lot_trace` (`tenant_id`,`item_id`,`lot_id`,`company_id`),
  CONSTRAINT `fk_ddt_line_lot_context` FOREIGN KEY (`tenant_id`, `item_id`, `lot_id`) REFERENCES `inventory_lot` (`tenant_id`, `item_id`, `id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_ddt_line_lot_delivery_line` FOREIGN KEY (`delivery_note_line_id`) REFERENCES `delivery_note_line` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_ddt_line_lot_movement` FOREIGN KEY (`movement_id`) REFERENCES `inventory_movement` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `chk_ddt_line_lot_quantity` CHECK ((`quantity` > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `delivery_note_line_lot`
--

LOCK TABLES `delivery_note_line_lot` WRITE;
/*!40000 ALTER TABLE `delivery_note_line_lot` DISABLE KEYS */;
/*!40000 ALTER TABLE `delivery_note_line_lot` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `delivery_note_line_serial`
--

DROP TABLE IF EXISTS `delivery_note_line_serial`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `delivery_note_line_serial` (
  `delivery_note_line_id` bigint NOT NULL,
  `serial_id` bigint NOT NULL,
  `out_movement_id` bigint NOT NULL,
  PRIMARY KEY (`delivery_note_line_id`,`serial_id`),
  UNIQUE KEY `uk_ddt_serial_out_movement` (`out_movement_id`),
  KEY `idx_ddt_serial` (`serial_id`),
  CONSTRAINT `fk_ddt_serial_line` FOREIGN KEY (`delivery_note_line_id`) REFERENCES `delivery_note_line` (`id`),
  CONSTRAINT `fk_ddt_serial_master` FOREIGN KEY (`serial_id`) REFERENCES `inventory_serial` (`id`),
  CONSTRAINT `fk_ddt_serial_out` FOREIGN KEY (`out_movement_id`) REFERENCES `inventory_movement` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `delivery_note_line_serial`
--

LOCK TABLES `delivery_note_line_serial` WRITE;
/*!40000 ALTER TABLE `delivery_note_line_serial` DISABLE KEYS */;
/*!40000 ALTER TABLE `delivery_note_line_serial` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `document_sequence`
--

DROP TABLE IF EXISTS `document_sequence`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `document_sequence` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `document_type` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `prefix` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `next_number` bigint NOT NULL,
  `padding_size` int NOT NULL,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_document_sequence_tenant_company_type` (`tenant_id`,`company_id`,`document_type`),
  KEY `idx_document_sequence_tenant` (`tenant_id`)
) ENGINE=InnoDB AUTO_INCREMENT=17 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `document_sequence`
--

LOCK TABLES `document_sequence` WRITE;
/*!40000 ALTER TABLE `document_sequence` DISABLE KEYS */;
/*!40000 ALTER TABLE `document_sequence` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `document_template`
--

DROP TABLE IF EXISTS `document_template`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `document_template` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `code` varchar(80) NOT NULL,
  `name` varchar(180) NOT NULL,
  `document_type` varchar(30) NOT NULL,
  `template_html` tinytext NOT NULL,
  `active` bit(1) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_at` datetime NOT NULL,
  PRIMARY KEY (`id`),
  KEY `fk_doc_template_tenant` (`tenant_id`),
  CONSTRAINT `fk_doc_template_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenant` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `document_template`
--

LOCK TABLES `document_template` WRITE;
/*!40000 ALTER TABLE `document_template` DISABLE KEYS */;
/*!40000 ALTER TABLE `document_template` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `fixed_asset`
--

DROP TABLE IF EXISTS `fixed_asset`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `fixed_asset` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `invoice_line_id` bigint DEFAULT NULL,
  `description` varchar(180) NOT NULL,
  `acquisition_cost` decimal(15,2) NOT NULL,
  `in_service_date` date NOT NULL,
  `useful_life_months` int NOT NULL,
  `asset_account_id` bigint NOT NULL,
  `fund_account_id` bigint NOT NULL,
  `expense_account_id` bigint NOT NULL,
  `capitalization_entry_id` bigint DEFAULT NULL,
  `first_depreciation_entry_id` bigint DEFAULT NULL,
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `category_id` bigint DEFAULT NULL,
  `depreciation_method` varchar(30) NOT NULL DEFAULT 'STRAIGHT_LINE',
  `gain_account_id` bigint DEFAULT NULL,
  `loss_account_id` bigint DEFAULT NULL,
  `origin_type` varchar(30) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'SUPPLIER_INVOICE',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_fixed_asset_scope_id` (`tenant_id`,`company_id`,`id`),
  UNIQUE KEY `uk_fixed_asset_invoice_line` (`invoice_line_id`),
  UNIQUE KEY `uk_fixed_asset_capitalization` (`capitalization_entry_id`),
  UNIQUE KEY `uk_fixed_asset_first_depreciation` (`first_depreciation_entry_id`),
  KEY `idx_fixed_asset_company` (`tenant_id`,`company_id`,`id`),
  KEY `fk_fixed_asset_account` (`asset_account_id`),
  KEY `fk_fixed_asset_fund` (`fund_account_id`),
  KEY `fk_fixed_asset_expense` (`expense_account_id`),
  KEY `idx_fixed_asset_category` (`tenant_id`,`company_id`,`category_id`),
  KEY `fk_fixed_asset_gain_account` (`tenant_id`,`company_id`,`gain_account_id`),
  KEY `fk_fixed_asset_loss_account` (`tenant_id`,`company_id`,`loss_account_id`),
  KEY `idx_fa_scope_origin` (`tenant_id`,`company_id`,`origin_type`,`id`),
  KEY `fk_fa_capitalization_scope` (`tenant_id`,`company_id`,`capitalization_entry_id`),
  CONSTRAINT `fk_fa_capitalization_scope` FOREIGN KEY (`tenant_id`, `company_id`, `capitalization_entry_id`) REFERENCES `journal_entry` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `fk_fixed_asset_account` FOREIGN KEY (`asset_account_id`) REFERENCES `account` (`id`),
  CONSTRAINT `fk_fixed_asset_capitalization` FOREIGN KEY (`capitalization_entry_id`) REFERENCES `journal_entry` (`id`),
  CONSTRAINT `fk_fixed_asset_category` FOREIGN KEY (`tenant_id`, `company_id`, `category_id`) REFERENCES `fixed_asset_category` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `fk_fixed_asset_company` FOREIGN KEY (`tenant_id`, `company_id`) REFERENCES `company` (`tenant_id`, `id`),
  CONSTRAINT `fk_fixed_asset_expense` FOREIGN KEY (`expense_account_id`) REFERENCES `account` (`id`),
  CONSTRAINT `fk_fixed_asset_first_depreciation` FOREIGN KEY (`first_depreciation_entry_id`) REFERENCES `journal_entry` (`id`),
  CONSTRAINT `fk_fixed_asset_fund` FOREIGN KEY (`fund_account_id`) REFERENCES `account` (`id`),
  CONSTRAINT `fk_fixed_asset_gain_account` FOREIGN KEY (`tenant_id`, `company_id`, `gain_account_id`) REFERENCES `account` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `fk_fixed_asset_invoice_line` FOREIGN KEY (`invoice_line_id`) REFERENCES `supplier_invoice_line` (`id`),
  CONSTRAINT `fk_fixed_asset_loss_account` FOREIGN KEY (`tenant_id`, `company_id`, `loss_account_id`) REFERENCES `account` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `chk_fa_new_origin_category` CHECK (((`origin_type` = _utf8mb4'SUPPLIER_INVOICE') or (`category_id` is not null))),
  CONSTRAINT `chk_fa_origin_document` CHECK ((((`origin_type` = _utf8mb4'SUPPLIER_INVOICE') and (`invoice_line_id` is not null) and (`capitalization_entry_id` is not null)) or ((`origin_type` = _utf8mb4'DIRECT_ACQUISITION') and (`invoice_line_id` is null) and (`capitalization_entry_id` is not null)) or ((`origin_type` = _utf8mb4'OPENING_BALANCE') and (`invoice_line_id` is null)))),
  CONSTRAINT `chk_fa_origin_type` CHECK ((`origin_type` in (_utf8mb4'SUPPLIER_INVOICE',_utf8mb4'DIRECT_ACQUISITION',_utf8mb4'OPENING_BALANCE'))),
  CONSTRAINT `chk_fixed_asset_category_accounts` CHECK (((`category_id` is null) or ((`gain_account_id` is not null) and (`loss_account_id` is not null)))),
  CONSTRAINT `chk_fixed_asset_cost` CHECK ((`acquisition_cost` > 0)),
  CONSTRAINT `chk_fixed_asset_life` CHECK ((`useful_life_months` > 0)),
  CONSTRAINT `chk_fixed_asset_method` CHECK ((`depreciation_method` = _utf8mb4'STRAIGHT_LINE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `fixed_asset`
--

LOCK TABLES `fixed_asset` WRITE;
/*!40000 ALTER TABLE `fixed_asset` DISABLE KEYS */;
/*!40000 ALTER TABLE `fixed_asset` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `fixed_asset_account_role`
--

DROP TABLE IF EXISTS `fixed_asset_account_role`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `fixed_asset_account_role` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `account_id` bigint NOT NULL,
  `account_role` varchar(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `active` bit(1) NOT NULL DEFAULT b'1',
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_fa_account_role_scope` (`tenant_id`,`company_id`,`account_role`,`account_id`),
  KEY `idx_fa_account_role_account` (`tenant_id`,`company_id`,`account_id`),
  CONSTRAINT `fk_fa_account_role_account` FOREIGN KEY (`tenant_id`, `company_id`, `account_id`) REFERENCES `account` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `fk_fa_account_role_company` FOREIGN KEY (`tenant_id`, `company_id`) REFERENCES `company` (`tenant_id`, `id`),
  CONSTRAINT `chk_fa_account_role` CHECK ((`account_role` in (_utf8mb4'ASSET',_utf8mb4'FUND',_utf8mb4'EXPENSE',_utf8mb4'GAIN',_utf8mb4'LOSS')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `fixed_asset_account_role`
--

LOCK TABLES `fixed_asset_account_role` WRITE;
/*!40000 ALTER TABLE `fixed_asset_account_role` DISABLE KEYS */;
/*!40000 ALTER TABLE `fixed_asset_account_role` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `fixed_asset_category`
--

DROP TABLE IF EXISTS `fixed_asset_category`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `fixed_asset_category` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `code` varchar(30) NOT NULL,
  `name` varchar(180) NOT NULL,
  `description` varchar(500) DEFAULT NULL,
  `default_useful_life_months` int NOT NULL,
  `depreciation_method` varchar(30) NOT NULL DEFAULT 'STRAIGHT_LINE',
  `asset_account_id` bigint NOT NULL,
  `fund_account_id` bigint NOT NULL,
  `expense_account_id` bigint NOT NULL,
  `gain_account_id` bigint NOT NULL,
  `loss_account_id` bigint NOT NULL,
  `active` bit(1) NOT NULL DEFAULT b'1',
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_fa_category_scope_code` (`tenant_id`,`company_id`,`code`),
  UNIQUE KEY `uk_fa_category_scope_id` (`tenant_id`,`company_id`,`id`),
  KEY `idx_fa_category_active` (`tenant_id`,`company_id`,`active`),
  KEY `fk_fa_category_asset_account` (`tenant_id`,`company_id`,`asset_account_id`),
  KEY `fk_fa_category_fund_account` (`tenant_id`,`company_id`,`fund_account_id`),
  KEY `fk_fa_category_expense_account` (`tenant_id`,`company_id`,`expense_account_id`),
  KEY `fk_fa_category_gain_account` (`tenant_id`,`company_id`,`gain_account_id`),
  KEY `fk_fa_category_loss_account` (`tenant_id`,`company_id`,`loss_account_id`),
  CONSTRAINT `fk_fa_category_asset_account` FOREIGN KEY (`tenant_id`, `company_id`, `asset_account_id`) REFERENCES `account` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `fk_fa_category_company` FOREIGN KEY (`tenant_id`, `company_id`) REFERENCES `company` (`tenant_id`, `id`),
  CONSTRAINT `fk_fa_category_expense_account` FOREIGN KEY (`tenant_id`, `company_id`, `expense_account_id`) REFERENCES `account` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `fk_fa_category_fund_account` FOREIGN KEY (`tenant_id`, `company_id`, `fund_account_id`) REFERENCES `account` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `fk_fa_category_gain_account` FOREIGN KEY (`tenant_id`, `company_id`, `gain_account_id`) REFERENCES `account` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `fk_fa_category_loss_account` FOREIGN KEY (`tenant_id`, `company_id`, `loss_account_id`) REFERENCES `account` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `chk_fa_category_code` CHECK ((char_length(trim(`code`)) > 0)),
  CONSTRAINT `chk_fa_category_distinct_accounts` CHECK (((`asset_account_id` <> `fund_account_id`) and (`asset_account_id` <> `expense_account_id`) and (`asset_account_id` <> `gain_account_id`) and (`asset_account_id` <> `loss_account_id`) and (`fund_account_id` <> `expense_account_id`) and (`fund_account_id` <> `gain_account_id`) and (`fund_account_id` <> `loss_account_id`) and (`expense_account_id` <> `gain_account_id`) and (`expense_account_id` <> `loss_account_id`) and (`gain_account_id` <> `loss_account_id`))),
  CONSTRAINT `chk_fa_category_method` CHECK ((`depreciation_method` = _utf8mb4'STRAIGHT_LINE')),
  CONSTRAINT `chk_fa_category_name` CHECK ((char_length(trim(`name`)) > 0)),
  CONSTRAINT `chk_fa_category_useful_life` CHECK ((`default_useful_life_months` between 1 and 600))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `fixed_asset_category`
--

LOCK TABLES `fixed_asset_category` WRITE;
/*!40000 ALTER TABLE `fixed_asset_category` DISABLE KEYS */;
/*!40000 ALTER TABLE `fixed_asset_category` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `fixed_asset_counterpart_policy`
--

DROP TABLE IF EXISTS `fixed_asset_counterpart_policy`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `fixed_asset_counterpart_policy` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `purpose` varchar(30) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `account_id` bigint NOT NULL,
  `active` bit(1) NOT NULL DEFAULT b'1',
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_fa_counterpart_scope` (`tenant_id`,`company_id`,`purpose`,`account_id`),
  KEY `idx_fa_counterpart_account` (`tenant_id`,`company_id`,`account_id`),
  CONSTRAINT `fk_fa_counterpart_account` FOREIGN KEY (`tenant_id`, `company_id`, `account_id`) REFERENCES `account` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `fk_fa_counterpart_company` FOREIGN KEY (`tenant_id`, `company_id`) REFERENCES `company` (`tenant_id`, `id`),
  CONSTRAINT `chk_fa_counterpart_purpose` CHECK ((`purpose` in (_utf8mb4'DIRECT_ACQUISITION',_utf8mb4'OPENING_BALANCE')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `fixed_asset_counterpart_policy`
--

LOCK TABLES `fixed_asset_counterpart_policy` WRITE;
/*!40000 ALTER TABLE `fixed_asset_counterpart_policy` DISABLE KEYS */;
/*!40000 ALTER TABLE `fixed_asset_counterpart_policy` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `fixed_asset_depreciation`
--

DROP TABLE IF EXISTS `fixed_asset_depreciation`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `fixed_asset_depreciation` (
  `asset_id` bigint NOT NULL,
  `installment_no` int NOT NULL,
  `journal_entry_id` bigint NOT NULL,
  PRIMARY KEY (`asset_id`,`installment_no`),
  UNIQUE KEY `uk_fixed_asset_depreciation_journal` (`journal_entry_id`),
  CONSTRAINT `fk_fixed_asset_depreciation_asset` FOREIGN KEY (`asset_id`) REFERENCES `fixed_asset` (`id`),
  CONSTRAINT `fk_fixed_asset_depreciation_journal` FOREIGN KEY (`journal_entry_id`) REFERENCES `journal_entry` (`id`),
  CONSTRAINT `chk_fixed_asset_depreciation_no` CHECK ((`installment_no` > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `fixed_asset_depreciation`
--

LOCK TABLES `fixed_asset_depreciation` WRITE;
/*!40000 ALTER TABLE `fixed_asset_depreciation` DISABLE KEYS */;
/*!40000 ALTER TABLE `fixed_asset_depreciation` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `fixed_asset_depreciation_reversal`
--

DROP TABLE IF EXISTS `fixed_asset_depreciation_reversal`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `fixed_asset_depreciation_reversal` (
  `original_entry_id` bigint NOT NULL,
  `reversal_entry_id` bigint NOT NULL,
  `asset_id` bigint NOT NULL,
  `installment_no` int NOT NULL,
  PRIMARY KEY (`original_entry_id`),
  UNIQUE KEY `uk_fixed_asset_reversal_entry` (`reversal_entry_id`),
  KEY `idx_fixed_asset_reversal_asset` (`asset_id`,`installment_no`),
  CONSTRAINT `fk_fixed_asset_reversal_entry` FOREIGN KEY (`reversal_entry_id`) REFERENCES `journal_entry` (`id`),
  CONSTRAINT `fk_fixed_asset_reversal_installment` FOREIGN KEY (`asset_id`, `installment_no`) REFERENCES `fixed_asset_depreciation` (`asset_id`, `installment_no`),
  CONSTRAINT `fk_fixed_asset_reversal_original` FOREIGN KEY (`original_entry_id`) REFERENCES `journal_entry` (`id`),
  CONSTRAINT `chk_fixed_asset_reversal_entries` CHECK ((`original_entry_id` <> `reversal_entry_id`))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `fixed_asset_depreciation_reversal`
--

LOCK TABLES `fixed_asset_depreciation_reversal` WRITE;
/*!40000 ALTER TABLE `fixed_asset_depreciation_reversal` DISABLE KEYS */;
/*!40000 ALTER TABLE `fixed_asset_depreciation_reversal` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `fixed_asset_disposal`
--

DROP TABLE IF EXISTS `fixed_asset_disposal`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `fixed_asset_disposal` (
  `asset_id` bigint NOT NULL,
  `journal_entry_id` bigint NOT NULL,
  `loss_amount` decimal(15,2) NOT NULL,
  PRIMARY KEY (`asset_id`),
  UNIQUE KEY `uk_fixed_asset_disposal_entry` (`journal_entry_id`),
  CONSTRAINT `fk_fixed_asset_disposal_asset` FOREIGN KEY (`asset_id`) REFERENCES `fixed_asset` (`id`),
  CONSTRAINT `fk_fixed_asset_disposal_entry` FOREIGN KEY (`journal_entry_id`) REFERENCES `journal_entry` (`id`),
  CONSTRAINT `chk_fixed_asset_disposal_loss` CHECK ((`loss_amount` >= 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `fixed_asset_disposal`
--

LOCK TABLES `fixed_asset_disposal` WRITE;
/*!40000 ALTER TABLE `fixed_asset_disposal` DISABLE KEYS */;
/*!40000 ALTER TABLE `fixed_asset_disposal` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `fixed_asset_disposal_reversal`
--

DROP TABLE IF EXISTS `fixed_asset_disposal_reversal`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `fixed_asset_disposal_reversal` (
  `original_entry_id` bigint NOT NULL,
  `reversal_entry_id` bigint NOT NULL,
  `asset_id` bigint NOT NULL,
  PRIMARY KEY (`original_entry_id`),
  UNIQUE KEY `uk_fixed_asset_disposal_reversal_entry` (`reversal_entry_id`),
  UNIQUE KEY `uk_fadr_asset_pair` (`asset_id`,`original_entry_id`,`reversal_entry_id`),
  KEY `idx_fixed_asset_disposal_reversal_asset` (`asset_id`),
  CONSTRAINT `fk_fixed_asset_disposal_reversal_asset` FOREIGN KEY (`asset_id`) REFERENCES `fixed_asset_disposal` (`asset_id`),
  CONSTRAINT `fk_fixed_asset_disposal_reversal_entry` FOREIGN KEY (`reversal_entry_id`) REFERENCES `journal_entry` (`id`),
  CONSTRAINT `fk_fixed_asset_disposal_reversal_original` FOREIGN KEY (`original_entry_id`) REFERENCES `journal_entry` (`id`),
  CONSTRAINT `chk_fixed_asset_disposal_reversal_entries` CHECK ((`original_entry_id` <> `reversal_entry_id`))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `fixed_asset_disposal_reversal`
--

LOCK TABLES `fixed_asset_disposal_reversal` WRITE;
/*!40000 ALTER TABLE `fixed_asset_disposal_reversal` DISABLE KEYS */;
/*!40000 ALTER TABLE `fixed_asset_disposal_reversal` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `fixed_asset_master`
--

DROP TABLE IF EXISTS `fixed_asset_master`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `fixed_asset_master` (
  `asset_id` bigint NOT NULL,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `asset_code` varchar(40) NOT NULL,
  `display_name` varchar(180) NOT NULL,
  `inventory_number` varchar(80) DEFAULT NULL,
  `serial_number` varchar(100) DEFAULT NULL,
  `manufacturer` varchar(100) DEFAULT NULL,
  `model` varchar(100) DEFAULT NULL,
  `site_name` varchar(150) DEFAULT NULL,
  `physical_location` varchar(150) DEFAULT NULL,
  `cost_center` varchar(100) DEFAULT NULL,
  `custodian` varchar(150) DEFAULT NULL,
  `notes` varchar(2000) DEFAULT NULL,
  `version_no` bigint NOT NULL DEFAULT '0',
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`asset_id`),
  UNIQUE KEY `uk_fa_master_scope_code` (`tenant_id`,`company_id`,`asset_code`),
  UNIQUE KEY `uk_fa_master_scope_inventory` (`tenant_id`,`company_id`,`inventory_number`),
  KEY `idx_fa_master_scope_name` (`tenant_id`,`company_id`,`display_name`),
  KEY `fk_fa_master_asset` (`tenant_id`,`company_id`,`asset_id`),
  CONSTRAINT `fk_fa_master_asset` FOREIGN KEY (`tenant_id`, `company_id`, `asset_id`) REFERENCES `fixed_asset` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `chk_fa_master_code` CHECK ((char_length(trim(`asset_code`)) > 0)),
  CONSTRAINT `chk_fa_master_inventory` CHECK (((`inventory_number` is null) or (char_length(trim(`inventory_number`)) > 0))),
  CONSTRAINT `chk_fa_master_name` CHECK ((char_length(trim(`display_name`)) > 0)),
  CONSTRAINT `chk_fa_master_version` CHECK ((`version_no` >= 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `fixed_asset_master`
--

LOCK TABLES `fixed_asset_master` WRITE;
/*!40000 ALTER TABLE `fixed_asset_master` DISABLE KEYS */;
/*!40000 ALTER TABLE `fixed_asset_master` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `fixed_asset_opening`
--

DROP TABLE IF EXISTS `fixed_asset_opening`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `fixed_asset_opening` (
  `asset_id` bigint NOT NULL,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `opening_date` date NOT NULL,
  `initial_fund` decimal(15,2) NOT NULL,
  `remaining_life_months` int NOT NULL,
  `accounting_mode` varchar(30) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `source_system` varchar(100) NOT NULL,
  `legacy_asset_code` varchar(100) NOT NULL,
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`asset_id`),
  UNIQUE KEY `uk_fa_opening_scope_asset` (`tenant_id`,`company_id`,`asset_id`),
  UNIQUE KEY `uk_fa_opening_external_asset` (`tenant_id`,`company_id`,`source_system`,`legacy_asset_code`),
  CONSTRAINT `fk_fa_opening_origin` FOREIGN KEY (`tenant_id`, `company_id`, `asset_id`) REFERENCES `fixed_asset_origin` (`tenant_id`, `company_id`, `asset_id`),
  CONSTRAINT `chk_fa_opening_date` CHECK ((dayofmonth(`opening_date`) = 1)),
  CONSTRAINT `chk_fa_opening_fund` CHECK ((`initial_fund` >= 0)),
  CONSTRAINT `chk_fa_opening_legacy_code` CHECK ((char_length(trim(`legacy_asset_code`)) > 0)),
  CONSTRAINT `chk_fa_opening_life` CHECK ((`remaining_life_months` between 0 and 600)),
  CONSTRAINT `chk_fa_opening_mode` CHECK ((`accounting_mode` in (_utf8mb4'ALREADY_POSTED',_utf8mb4'POST_OPENING_ENTRY'))),
  CONSTRAINT `chk_fa_opening_source` CHECK ((char_length(trim(`source_system`)) > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `fixed_asset_opening`
--

LOCK TABLES `fixed_asset_opening` WRITE;
/*!40000 ALTER TABLE `fixed_asset_opening` DISABLE KEYS */;
/*!40000 ALTER TABLE `fixed_asset_opening` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `fixed_asset_opening_allocation`
--

DROP TABLE IF EXISTS `fixed_asset_opening_allocation`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `fixed_asset_opening_allocation` (
  `asset_id` bigint NOT NULL,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `journal_line_id` bigint NOT NULL,
  `allocation_role` varchar(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `allocated_amount` decimal(15,2) NOT NULL,
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`asset_id`,`journal_line_id`,`allocation_role`),
  KEY `idx_fa_opening_allocation_asset` (`tenant_id`,`company_id`,`asset_id`),
  KEY `idx_fa_opening_allocation_line` (`tenant_id`,`company_id`,`journal_line_id`),
  CONSTRAINT `fk_fa_allocation_journal_line` FOREIGN KEY (`tenant_id`, `company_id`, `journal_line_id`) REFERENCES `journal_entry_line` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `fk_fa_allocation_opening` FOREIGN KEY (`tenant_id`, `company_id`, `asset_id`) REFERENCES `fixed_asset_opening` (`tenant_id`, `company_id`, `asset_id`),
  CONSTRAINT `chk_fa_allocation_amount` CHECK ((`allocated_amount` > 0)),
  CONSTRAINT `chk_fa_allocation_role` CHECK ((`allocation_role` in (_utf8mb4'HISTORICAL_COST',_utf8mb4'INITIAL_FUND')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `fixed_asset_opening_allocation`
--

LOCK TABLES `fixed_asset_opening_allocation` WRITE;
/*!40000 ALTER TABLE `fixed_asset_opening_allocation` DISABLE KEYS */;
/*!40000 ALTER TABLE `fixed_asset_opening_allocation` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `fixed_asset_origin`
--

DROP TABLE IF EXISTS `fixed_asset_origin`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `fixed_asset_origin` (
  `asset_id` bigint NOT NULL,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `operation_key` varchar(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `request_fingerprint` binary(32) NOT NULL,
  `acquisition_date` date NOT NULL,
  `document_reference` varchar(180) NOT NULL,
  `reason` varchar(500) NOT NULL,
  `counterpart_account_id` bigint DEFAULT NULL,
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`asset_id`),
  UNIQUE KEY `uk_fa_origin_scope_key` (`tenant_id`,`company_id`,`operation_key`),
  UNIQUE KEY `uk_fa_origin_scope_asset` (`tenant_id`,`company_id`,`asset_id`),
  KEY `idx_fa_origin_counterpart` (`tenant_id`,`company_id`,`counterpart_account_id`),
  CONSTRAINT `fk_fa_origin_asset` FOREIGN KEY (`tenant_id`, `company_id`, `asset_id`) REFERENCES `fixed_asset` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `fk_fa_origin_counterpart` FOREIGN KEY (`tenant_id`, `company_id`, `counterpart_account_id`) REFERENCES `account` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `chk_fa_origin_operation_key` CHECK ((char_length(trim(`operation_key`)) > 0)),
  CONSTRAINT `chk_fa_origin_reason` CHECK ((char_length(trim(`reason`)) > 0)),
  CONSTRAINT `chk_fa_origin_reference` CHECK ((char_length(trim(`document_reference`)) > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `fixed_asset_origin`
--

LOCK TABLES `fixed_asset_origin` WRITE;
/*!40000 ALTER TABLE `fixed_asset_origin` DISABLE KEYS */;
/*!40000 ALTER TABLE `fixed_asset_origin` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `fixed_asset_sale`
--

DROP TABLE IF EXISTS `fixed_asset_sale`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `fixed_asset_sale` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `asset_id` bigint NOT NULL,
  `operation_key` varchar(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `request_fingerprint` binary(32) NOT NULL,
  `sale_date` date NOT NULL,
  `reason` varchar(500) NOT NULL,
  `invoice_id` bigint NOT NULL,
  `invoice_line_id` bigint NOT NULL,
  `invoice_origin` varchar(30) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'FIXED_ASSET_SALE',
  `invoice_entry_id` bigint NOT NULL,
  `sale_entry_id` bigint NOT NULL,
  `currency_code` varchar(3) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'EUR',
  `historical_cost` decimal(15,2) NOT NULL,
  `accumulated_depreciation` decimal(15,2) NOT NULL,
  `carrying_amount` decimal(15,2) NOT NULL,
  `proceeds_net` decimal(15,2) NOT NULL,
  `tax_pct` decimal(7,2) NOT NULL,
  `tax_amount` decimal(15,2) NOT NULL,
  `invoice_total` decimal(15,2) NOT NULL,
  `gain_amount` decimal(15,2) NOT NULL,
  `loss_amount` decimal(15,2) NOT NULL,
  `asset_account_id` bigint NOT NULL,
  `fund_account_id` bigint NOT NULL,
  `gain_account_id` bigint NOT NULL,
  `loss_account_id` bigint NOT NULL,
  `revenue_account_id` bigint NOT NULL,
  `receivable_account_id` bigint NOT NULL,
  `vat_account_id` bigint NOT NULL,
  `credit_note_type` varchar(20) NOT NULL DEFAULT 'CUSTOMER',
  `credit_note_id` bigint DEFAULT NULL,
  `credit_note_entry_id` bigint DEFAULT NULL,
  `reversal_entry_id` bigint DEFAULT NULL,
  `reversal_date` date DEFAULT NULL,
  `reversal_reason` varchar(500) DEFAULT NULL,
  `active_asset_id` bigint GENERATED ALWAYS AS ((case when (`reversal_entry_id` is null) then `asset_id` else NULL end)) STORED,
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `reversed_at` timestamp NULL DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_fas_scope_id` (`tenant_id`,`company_id`,`id`),
  UNIQUE KEY `uk_fas_operation` (`tenant_id`,`company_id`,`operation_key`),
  UNIQUE KEY `uk_fas_invoice` (`invoice_id`),
  UNIQUE KEY `uk_fas_invoice_line` (`invoice_line_id`),
  UNIQUE KEY `uk_fas_invoice_entry` (`invoice_entry_id`),
  UNIQUE KEY `uk_fas_sale_entry` (`sale_entry_id`),
  UNIQUE KEY `uk_fas_active_asset` (`tenant_id`,`company_id`,`active_asset_id`),
  UNIQUE KEY `uk_fas_credit_note` (`credit_note_id`),
  UNIQUE KEY `uk_fas_credit_entry` (`credit_note_entry_id`),
  UNIQUE KEY `uk_fas_reversal_entry` (`reversal_entry_id`),
  KEY `idx_fas_asset_history` (`tenant_id`,`company_id`,`asset_id`,`sale_date`,`id`),
  KEY `fk_fas_invoice` (`tenant_id`,`company_id`,`invoice_id`,`invoice_origin`),
  KEY `fk_fas_invoice_line` (`tenant_id`,`invoice_id`,`invoice_line_id`),
  KEY `fk_fas_invoice_entry` (`tenant_id`,`company_id`,`invoice_entry_id`),
  KEY `fk_fas_sale_entry` (`tenant_id`,`company_id`,`sale_entry_id`),
  KEY `fk_fas_credit_note` (`tenant_id`,`company_id`,`invoice_id`,`credit_note_type`,`credit_note_id`),
  KEY `fk_fas_disposal_reversal` (`asset_id`,`sale_entry_id`,`reversal_entry_id`),
  KEY `fk_fas_credit_entry` (`tenant_id`,`company_id`,`credit_note_entry_id`),
  KEY `fk_fas_reversal_entry` (`tenant_id`,`company_id`,`reversal_entry_id`),
  KEY `fk_fas_asset_account` (`tenant_id`,`company_id`,`asset_account_id`),
  KEY `fk_fas_fund_account` (`tenant_id`,`company_id`,`fund_account_id`),
  KEY `fk_fas_gain_account` (`tenant_id`,`company_id`,`gain_account_id`),
  KEY `fk_fas_loss_account` (`tenant_id`,`company_id`,`loss_account_id`),
  KEY `fk_fas_revenue_account` (`tenant_id`,`company_id`,`revenue_account_id`),
  KEY `fk_fas_receivable_account` (`tenant_id`,`company_id`,`receivable_account_id`),
  KEY `fk_fas_vat_account` (`tenant_id`,`company_id`,`vat_account_id`),
  CONSTRAINT `fk_fas_asset` FOREIGN KEY (`tenant_id`, `company_id`, `asset_id`) REFERENCES `fixed_asset` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `fk_fas_asset_account` FOREIGN KEY (`tenant_id`, `company_id`, `asset_account_id`) REFERENCES `account` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `fk_fas_credit_entry` FOREIGN KEY (`tenant_id`, `company_id`, `credit_note_entry_id`) REFERENCES `journal_entry` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `fk_fas_credit_note` FOREIGN KEY (`tenant_id`, `company_id`, `invoice_id`, `credit_note_type`, `credit_note_id`) REFERENCES `credit_note` (`tenant_id`, `company_id`, `original_invoice_id`, `credit_note_type`, `id`),
  CONSTRAINT `fk_fas_disposal_anchor` FOREIGN KEY (`asset_id`) REFERENCES `fixed_asset_disposal` (`asset_id`),
  CONSTRAINT `fk_fas_disposal_reversal` FOREIGN KEY (`asset_id`, `sale_entry_id`, `reversal_entry_id`) REFERENCES `fixed_asset_disposal_reversal` (`asset_id`, `original_entry_id`, `reversal_entry_id`),
  CONSTRAINT `fk_fas_fund_account` FOREIGN KEY (`tenant_id`, `company_id`, `fund_account_id`) REFERENCES `account` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `fk_fas_gain_account` FOREIGN KEY (`tenant_id`, `company_id`, `gain_account_id`) REFERENCES `account` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `fk_fas_invoice` FOREIGN KEY (`tenant_id`, `company_id`, `invoice_id`, `invoice_origin`) REFERENCES `invoice` (`tenant_id`, `company_id`, `id`, `origin_type`),
  CONSTRAINT `fk_fas_invoice_entry` FOREIGN KEY (`tenant_id`, `company_id`, `invoice_entry_id`) REFERENCES `journal_entry` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `fk_fas_invoice_line` FOREIGN KEY (`tenant_id`, `invoice_id`, `invoice_line_id`) REFERENCES `invoice_line` (`tenant_id`, `invoice_id`, `id`),
  CONSTRAINT `fk_fas_loss_account` FOREIGN KEY (`tenant_id`, `company_id`, `loss_account_id`) REFERENCES `account` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `fk_fas_receivable_account` FOREIGN KEY (`tenant_id`, `company_id`, `receivable_account_id`) REFERENCES `account` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `fk_fas_revenue_account` FOREIGN KEY (`tenant_id`, `company_id`, `revenue_account_id`) REFERENCES `account` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `fk_fas_reversal_entry` FOREIGN KEY (`tenant_id`, `company_id`, `reversal_entry_id`) REFERENCES `journal_entry` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `fk_fas_sale_entry` FOREIGN KEY (`tenant_id`, `company_id`, `sale_entry_id`) REFERENCES `journal_entry` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `fk_fas_vat_account` FOREIGN KEY (`tenant_id`, `company_id`, `vat_account_id`) REFERENCES `account` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `chk_fas_cost` CHECK (((`historical_cost` > 0) and (`accumulated_depreciation` >= 0) and (`accumulated_depreciation` <= `historical_cost`) and (`carrying_amount` = (`historical_cost` - `accumulated_depreciation`)))),
  CONSTRAINT `chk_fas_credit_type` CHECK ((`credit_note_type` = _utf8mb4'CUSTOMER')),
  CONSTRAINT `chk_fas_currency` CHECK ((`currency_code` = _utf8mb4'EUR')),
  CONSTRAINT `chk_fas_distinct_accounts` CHECK (((`asset_account_id` not in (`fund_account_id`,`gain_account_id`,`loss_account_id`,`revenue_account_id`,`receivable_account_id`,`vat_account_id`)) and (`fund_account_id` not in (`gain_account_id`,`loss_account_id`,`revenue_account_id`,`receivable_account_id`,`vat_account_id`)) and (`gain_account_id` not in (`loss_account_id`,`revenue_account_id`,`receivable_account_id`,`vat_account_id`)) and (`loss_account_id` not in (`revenue_account_id`,`receivable_account_id`,`vat_account_id`)) and (`revenue_account_id` not in (`receivable_account_id`,`vat_account_id`)) and (`receivable_account_id` <> `vat_account_id`))),
  CONSTRAINT `chk_fas_distinct_entries` CHECK ((`invoice_entry_id` <> `sale_entry_id`)),
  CONSTRAINT `chk_fas_origin` CHECK ((`invoice_origin` = _utf8mb4'FIXED_ASSET_SALE')),
  CONSTRAINT `chk_fas_proceeds` CHECK (((`proceeds_net` > 0) and (`tax_pct` between 0 and 100) and (`tax_amount` >= 0) and (`tax_amount` = round(((`proceeds_net` * `tax_pct`) / 100),2)) and (`invoice_total` = (`proceeds_net` + `tax_amount`)))),
  CONSTRAINT `chk_fas_result` CHECK (((`gain_amount` >= 0) and (`loss_amount` >= 0) and (`gain_amount` = greatest((`proceeds_net` - `carrying_amount`),0)) and (`loss_amount` = greatest((`carrying_amount` - `proceeds_net`),0)) and (((`accumulated_depreciation` + `proceeds_net`) + `loss_amount`) <= 9999999999999.99))),
  CONSTRAINT `chk_fas_reversal` CHECK ((((`credit_note_id` is null) and (`credit_note_entry_id` is null) and (`reversal_entry_id` is null) and (`reversal_date` is null) and (`reversal_reason` is null) and (`reversed_at` is null)) or ((`credit_note_id` is not null) and (`credit_note_entry_id` is not null) and (`reversal_entry_id` is not null) and (`reversal_date` is not null) and (`reversal_reason` is not null) and (`reversed_at` is not null) and (`reversal_date` >= `sale_date`) and (char_length(trim(`reversal_reason`)) > 0) and (`credit_note_entry_id` not in (`invoice_entry_id`,`sale_entry_id`,`reversal_entry_id`)) and (`reversal_entry_id` not in (`invoice_entry_id`,`sale_entry_id`))))),
  CONSTRAINT `chk_fas_text` CHECK (((char_length(trim(`operation_key`)) > 0) and (char_length(trim(`reason`)) > 0)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `fixed_asset_sale`
--

LOCK TABLES `fixed_asset_sale` WRITE;
/*!40000 ALTER TABLE `fixed_asset_sale` DISABLE KEYS */;
/*!40000 ALTER TABLE `fixed_asset_sale` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `flyway_schema_history`
--

DROP TABLE IF EXISTS `flyway_schema_history`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `flyway_schema_history` (
  `installed_rank` int NOT NULL,
  `version` varchar(50) DEFAULT NULL,
  `description` varchar(200) NOT NULL,
  `type` varchar(20) NOT NULL,
  `script` varchar(1000) NOT NULL,
  `checksum` int DEFAULT NULL,
  `installed_by` varchar(100) NOT NULL,
  `installed_on` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `execution_time` int NOT NULL,
  `success` tinyint(1) NOT NULL,
  PRIMARY KEY (`installed_rank`),
  KEY `flyway_schema_history_s_idx` (`success`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `flyway_schema_history`
--

LOCK TABLES `flyway_schema_history` WRITE;
/*!40000 ALTER TABLE `flyway_schema_history` DISABLE KEYS */;
INSERT INTO `flyway_schema_history` VALUES (1,'1','init','SQL','V1__init.sql',1360899775,'root','2026-12-26 18:07:56',453,1),(2,'2','supplier invoice unique receipt','SQL','V2__supplier_invoice_unique_receipt.sql',1664283129,'root','2026-12-26 18:07:56',3,1),(3,'3','item purchase price','SQL','V3__item_purchase_price.sql',-1304951914,'root','2026-12-26 18:07:56',6,1),(4,'4','purchase order line uom','SQL','V4__purchase_order_line_uom.sql',626970204,'root','2026-12-26 18:07:56',4,1),(5,'5','goods receipt unique purchase order','SQL','V5__goods_receipt_unique_purchase_order.sql',-400995934,'root','2026-12-26 18:07:56',3,1),(6,'6','supplier invoice line uom snapshot','SQL','V6__supplier_invoice_line_uom_snapshot.sql',-1239444003,'root','2026-12-26 18:07:56',3,1),(7,'7','sales line uom snapshot','SQL','V7__sales_line_uom_snapshot.sql',-980629307,'root','2026-12-26 18:07:56',17,1),(8,'8','allow multiple goods receipts','SQL','V8__allow_multiple_goods_receipts.sql',1065059442,'root','2026-12-26 18:07:56',2,1),(9,'9','credit notes v2','SQL','V9__credit_notes_v2.sql',-1906745224,'root','2026-12-26 18:07:56',22,1),(10,'10','supplier credit note compensation','SQL','V10__supplier_credit_note_compensation.sql',-1664040414,'root','2026-12-26 18:07:56',17,1),(11,'11','customer credit note compensation','SQL','V11__customer_credit_note_compensation.sql',1160452534,'root','2026-12-26 18:07:56',6,1),(12,'12','inventory location transfer','SQL','V12__inventory_location_transfer.sql',-373215635,'root','2026-12-26 18:07:56',6,1),(13,'13','allow unlocated inventory transfer source','SQL','V13__allow_unlocated_inventory_transfer_source.sql',-1581458141,'root','2026-12-26 18:07:56',8,1),(14,'14','inventory lot tracking','SQL','V14__inventory_lot_tracking.sql',1010624432,'root','2026-12-26 18:07:56',38,1),(15,'15','item locations and receipt placements','SQL','V15__item_locations_and_receipt_placements.sql',-1436606691,'root','2026-12-26 18:07:56',10,1),(16,'16','inventory serial stock','SQL','V16__inventory_serial_stock.sql',1960118353,'root','2026-12-26 18:07:56',3,1),(17,'17','inventory serial location transfer','SQL','V17__inventory_serial_location_transfer.sql',-679538499,'root','2026-12-26 18:07:56',13,1),(18,'18','delivery note line serial','SQL','V18__delivery_note_line_serial.sql',-898025852,'root','2026-12-26 18:07:56',4,1),(19,'19','company tracking scope','SQL','V19__company_tracking_scope.sql',-1662887288,'root','2026-12-26 18:07:56',23,1),(20,'20','goods receipt line serial','SQL','V20__goods_receipt_line_serial.sql',-739803555,'root','2026-12-26 18:07:56',4,1),(21,'21','bank statement lines','SQL','V21__bank_statement_lines.sql',-296751388,'root','2026-12-26 18:07:56',5,1),(22,'22','fixed assets','SQL','V22__fixed_assets.sql',-763633922,'root','2026-12-26 18:07:56',7,1),(23,'23','fixed asset depreciation','SQL','V23__fixed_asset_depreciation.sql',1479964834,'root','2026-12-26 18:07:56',4,1),(24,'24','fixed asset depreciation reversal','SQL','V24__fixed_asset_depreciation_reversal.sql',-1716649412,'root','2026-12-26 18:07:56',4,1),(25,'25','fixed asset disposal','SQL','V25__fixed_asset_disposal.sql',-196421570,'root','2026-12-26 18:07:56',3,1),(26,'26','fixed asset disposal reversal','SQL','V26__fixed_asset_disposal_reversal.sql',-1472443204,'root','2026-12-26 18:07:56',3,1),(27,'27','accounting periods','SQL','V27__accounting_periods.sql',573861181,'root','2026-12-26 18:07:56',4,1),(28,'28','fixed asset categories','SQL','V28__fixed_asset_categories.sql',1951696895,'root','2026-12-26 18:07:56',21,1),(29,'29','fixed asset master','SQL','V29__fixed_asset_master.sql',-157374093,'root','2026-12-26 18:07:56',9,1),(30,'30','fixed asset acquisition origins','SQL','V30__fixed_asset_acquisition_origins.sql',-2057804057,'root','2026-12-26 18:07:56',33,1),(31,'31','fixed asset chart accounts','SQL','V31__fixed_asset_chart_accounts.sql',-28044293,'root','2026-12-26 18:07:56',3,1),(32,'32','fixed asset account roles','SQL','V32__fixed_asset_account_roles.sql',290602913,'root','2026-12-26 18:07:57',4,1),(33,'33','fixed asset sales','SQL','V33__fixed_asset_sales.sql',1357564514,'root','2026-12-26 18:07:57',32,1);
/*!40000 ALTER TABLE `flyway_schema_history` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `goods_receipt`
--

DROP TABLE IF EXISTS `goods_receipt`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `goods_receipt` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `receipt_number` varchar(50) NOT NULL,
  `receipt_date` date NOT NULL,
  `purchase_order_id` bigint NOT NULL,
  `supplier_id` bigint NOT NULL,
  `notes` varchar(1000) DEFAULT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  `warehouse_id` bigint DEFAULT NULL,
  `location_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_goods_receipt_tenant_company_number` (`tenant_id`,`company_id`,`receipt_number`),
  KEY `idx_goods_receipt_order` (`tenant_id`,`purchase_order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `goods_receipt`
--

LOCK TABLES `goods_receipt` WRITE;
/*!40000 ALTER TABLE `goods_receipt` DISABLE KEYS */;
/*!40000 ALTER TABLE `goods_receipt` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `goods_receipt_line`
--

DROP TABLE IF EXISTS `goods_receipt_line`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `goods_receipt_line` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `goods_receipt_id` bigint NOT NULL,
  `line_no` int NOT NULL,
  `purchase_order_line_id` bigint NOT NULL,
  `item_id` bigint DEFAULT NULL,
  `description` varchar(500) NOT NULL,
  `quantity_received` decimal(15,3) NOT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  `unit_cost` decimal(15,4) DEFAULT NULL,
  `total_cost` decimal(15,4) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_goods_receipt_line_receipt` (`tenant_id`,`goods_receipt_id`),
  KEY `idx_goods_receipt_line_item` (`tenant_id`,`item_id`),
  KEY `FKff5scxf5vgristhdleqkhh0p` (`goods_receipt_id`),
  CONSTRAINT `FKff5scxf5vgristhdleqkhh0p` FOREIGN KEY (`goods_receipt_id`) REFERENCES `goods_receipt` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `goods_receipt_line`
--

LOCK TABLES `goods_receipt_line` WRITE;
/*!40000 ALTER TABLE `goods_receipt_line` DISABLE KEYS */;
/*!40000 ALTER TABLE `goods_receipt_line` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `goods_receipt_line_lot`
--

DROP TABLE IF EXISTS `goods_receipt_line_lot`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `goods_receipt_line_lot` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `goods_receipt_line_id` bigint NOT NULL,
  `item_id` bigint NOT NULL,
  `lot_id` bigint NOT NULL,
  `quantity` decimal(15,3) NOT NULL,
  `unit_cost` decimal(15,4) NOT NULL,
  `total_cost` decimal(15,4) NOT NULL,
  `movement_id` bigint DEFAULT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  `placement_location_key` bigint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_gr_line_lot` (`goods_receipt_line_id`,`lot_id`,`placement_location_key`),
  UNIQUE KEY `uk_gr_line_lot_movement` (`movement_id`),
  KEY `idx_gr_line_lot_trace` (`tenant_id`,`item_id`,`lot_id`,`company_id`),
  CONSTRAINT `fk_gr_line_lot_context` FOREIGN KEY (`tenant_id`, `item_id`, `lot_id`) REFERENCES `inventory_lot` (`tenant_id`, `item_id`, `id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_gr_line_lot_movement` FOREIGN KEY (`movement_id`) REFERENCES `inventory_movement` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_gr_line_lot_receipt_line` FOREIGN KEY (`goods_receipt_line_id`) REFERENCES `goods_receipt_line` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `chk_gr_line_lot_quantity` CHECK ((`quantity` > 0)),
  CONSTRAINT `chk_gr_line_lot_total_cost` CHECK ((`total_cost` > 0)),
  CONSTRAINT `chk_gr_line_lot_unit_cost` CHECK ((`unit_cost` > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `goods_receipt_line_lot`
--

LOCK TABLES `goods_receipt_line_lot` WRITE;
/*!40000 ALTER TABLE `goods_receipt_line_lot` DISABLE KEYS */;
/*!40000 ALTER TABLE `goods_receipt_line_lot` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `goods_receipt_line_placement`
--

DROP TABLE IF EXISTS `goods_receipt_line_placement`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `goods_receipt_line_placement` (
  `goods_receipt_line_id` bigint NOT NULL,
  `location_id` bigint NOT NULL,
  `movement_id` bigint NOT NULL,
  PRIMARY KEY (`goods_receipt_line_id`,`location_id`),
  UNIQUE KEY `uk_receipt_placement_movement` (`movement_id`),
  KEY `fk_receipt_placement_location` (`location_id`),
  CONSTRAINT `fk_receipt_placement_line` FOREIGN KEY (`goods_receipt_line_id`) REFERENCES `goods_receipt_line` (`id`),
  CONSTRAINT `fk_receipt_placement_location` FOREIGN KEY (`location_id`) REFERENCES `warehouse_location` (`id`),
  CONSTRAINT `fk_receipt_placement_movement` FOREIGN KEY (`movement_id`) REFERENCES `inventory_movement` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `goods_receipt_line_placement`
--

LOCK TABLES `goods_receipt_line_placement` WRITE;
/*!40000 ALTER TABLE `goods_receipt_line_placement` DISABLE KEYS */;
/*!40000 ALTER TABLE `goods_receipt_line_placement` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `goods_receipt_line_serial`
--

DROP TABLE IF EXISTS `goods_receipt_line_serial`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `goods_receipt_line_serial` (
  `goods_receipt_line_id` bigint NOT NULL,
  `serial_id` bigint NOT NULL,
  `inbound_movement_id` bigint NOT NULL,
  PRIMARY KEY (`goods_receipt_line_id`,`serial_id`),
  UNIQUE KEY `uk_receipt_serial_movement` (`inbound_movement_id`),
  KEY `idx_receipt_serial` (`serial_id`),
  CONSTRAINT `fk_receipt_serial_line` FOREIGN KEY (`goods_receipt_line_id`) REFERENCES `goods_receipt_line` (`id`),
  CONSTRAINT `fk_receipt_serial_master` FOREIGN KEY (`serial_id`) REFERENCES `inventory_serial` (`id`),
  CONSTRAINT `fk_receipt_serial_movement` FOREIGN KEY (`inbound_movement_id`) REFERENCES `inventory_movement` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `goods_receipt_line_serial`
--

LOCK TABLES `goods_receipt_line_serial` WRITE;
/*!40000 ALTER TABLE `goods_receipt_line_serial` DISABLE KEYS */;
/*!40000 ALTER TABLE `goods_receipt_line_serial` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `inventory_average_balance`
--

DROP TABLE IF EXISTS `inventory_average_balance`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `inventory_average_balance` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `item_id` bigint NOT NULL,
  `current_qty` decimal(15,3) NOT NULL,
  `current_total_value` decimal(15,4) NOT NULL,
  `current_avg_unit_cost` decimal(15,4) NOT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_inv_avg_balance_tenant_item` (`tenant_id`,`item_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `inventory_average_balance`
--

LOCK TABLES `inventory_average_balance` WRITE;
/*!40000 ALTER TABLE `inventory_average_balance` DISABLE KEYS */;
/*!40000 ALTER TABLE `inventory_average_balance` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `inventory_layer`
--

DROP TABLE IF EXISTS `inventory_layer`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `inventory_layer` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `warehouse_id` bigint NOT NULL,
  `location_id` bigint DEFAULT NULL,
  `item_id` bigint NOT NULL,
  `lot_id` bigint DEFAULT NULL,
  `source_movement_id` bigint NOT NULL,
  `layer_date` date NOT NULL,
  `original_qty` decimal(15,3) NOT NULL,
  `remaining_qty` decimal(15,3) NOT NULL,
  `unit_cost` decimal(15,4) NOT NULL,
  `closed` bit(1) NOT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_inv_layer_tenant_item_date` (`tenant_id`,`item_id`,`layer_date`,`id`),
  KEY `idx_inv_layer_tenant_item_open` (`tenant_id`,`item_id`,`closed`),
  KEY `idx_inv_layer_source_movement` (`tenant_id`,`source_movement_id`),
  KEY `idx_inv_layer_company_item_fifo` (`tenant_id`,`company_id`,`warehouse_id`,`item_id`,`closed`,`layer_date`,`id`),
  KEY `idx_inv_layer_company_source` (`tenant_id`,`company_id`,`source_movement_id`),
  KEY `idx_inv_layer_lot_fifo` (`tenant_id`,`company_id`,`warehouse_id`,`item_id`,`location_id`,`lot_id`,`closed`,`layer_date`,`id`),
  KEY `idx_inv_layer_lot_context` (`tenant_id`,`item_id`,`lot_id`,`company_id`,`closed`),
  CONSTRAINT `fk_inv_layer_lot_context` FOREIGN KEY (`tenant_id`, `item_id`, `lot_id`) REFERENCES `inventory_lot` (`tenant_id`, `item_id`, `id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `inventory_layer`
--

LOCK TABLES `inventory_layer` WRITE;
/*!40000 ALTER TABLE `inventory_layer` DISABLE KEYS */;
/*!40000 ALTER TABLE `inventory_layer` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `inventory_layer_consumption`
--

DROP TABLE IF EXISTS `inventory_layer_consumption`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `inventory_layer_consumption` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `warehouse_id` bigint NOT NULL,
  `out_movement_id` bigint NOT NULL,
  `layer_id` bigint NOT NULL,
  `consumed_qty` decimal(15,3) NOT NULL,
  `unit_cost` decimal(15,4) NOT NULL,
  `total_cost` decimal(15,4) NOT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_inv_layer_cons_out` (`tenant_id`,`out_movement_id`),
  KEY `idx_inv_layer_cons_layer` (`tenant_id`,`layer_id`),
  KEY `idx_inv_layer_cons_company_out` (`tenant_id`,`company_id`,`out_movement_id`),
  KEY `idx_inv_layer_cons_company_layer` (`tenant_id`,`company_id`,`warehouse_id`,`layer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `inventory_layer_consumption`
--

LOCK TABLES `inventory_layer_consumption` WRITE;
/*!40000 ALTER TABLE `inventory_layer_consumption` DISABLE KEYS */;
/*!40000 ALTER TABLE `inventory_layer_consumption` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `inventory_location_transfer`
--

DROP TABLE IF EXISTS `inventory_location_transfer`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `inventory_location_transfer` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `warehouse_id` bigint NOT NULL,
  `item_id` bigint NOT NULL,
  `lot_id` bigint DEFAULT NULL,
  `source_location_id` bigint DEFAULT NULL,
  `target_location_id` bigint NOT NULL,
  `quantity` decimal(15,3) NOT NULL,
  `movement_date` date NOT NULL,
  `operation_key` varchar(120) NOT NULL,
  `status` varchar(20) NOT NULL,
  `out_movement_id` bigint DEFAULT NULL,
  `in_movement_id` bigint DEFAULT NULL,
  `notes` varchar(1000) DEFAULT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  `serial_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_location_transfer_operation` (`tenant_id`,`company_id`,`operation_key`),
  UNIQUE KEY `uk_location_transfer_out_movement` (`out_movement_id`),
  UNIQUE KEY `uk_location_transfer_in_movement` (`in_movement_id`),
  KEY `idx_location_transfer_context` (`tenant_id`,`company_id`,`warehouse_id`,`item_id`),
  KEY `idx_location_transfer_date` (`tenant_id`,`company_id`,`movement_date`),
  KEY `idx_inv_transfer_lot_context` (`tenant_id`,`item_id`,`lot_id`,`company_id`,`warehouse_id`,`movement_date`,`id`),
  KEY `fk_location_transfer_serial` (`serial_id`),
  CONSTRAINT `fk_inv_transfer_lot_context` FOREIGN KEY (`tenant_id`, `item_id`, `lot_id`) REFERENCES `inventory_lot` (`tenant_id`, `item_id`, `id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_location_transfer_serial` FOREIGN KEY (`serial_id`) REFERENCES `inventory_serial` (`id`),
  CONSTRAINT `chk_location_transfer_locations` CHECK (((`target_location_id` > 0) and ((`source_location_id` is null) or ((`source_location_id` > 0) and (`source_location_id` <> `target_location_id`))))),
  CONSTRAINT `chk_location_transfer_quantity` CHECK ((`quantity` > 0)),
  CONSTRAINT `chk_location_transfer_status` CHECK ((`status` in (_utf8mb4'PENDING',_utf8mb4'POSTED')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `inventory_location_transfer`
--

LOCK TABLES `inventory_location_transfer` WRITE;
/*!40000 ALTER TABLE `inventory_location_transfer` DISABLE KEYS */;
/*!40000 ALTER TABLE `inventory_location_transfer` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `inventory_location_transfer_allocation`
--

DROP TABLE IF EXISTS `inventory_location_transfer_allocation`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `inventory_location_transfer_allocation` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `warehouse_id` bigint NOT NULL,
  `transfer_id` bigint NOT NULL,
  `source_layer_id` bigint NOT NULL,
  `target_layer_id` bigint DEFAULT NULL,
  `allocated_qty` decimal(15,3) NOT NULL,
  `unit_cost` decimal(15,4) NOT NULL,
  `layer_date` date NOT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_location_transfer_source_layer` (`transfer_id`,`source_layer_id`),
  UNIQUE KEY `uk_location_transfer_target_layer` (`target_layer_id`),
  KEY `idx_location_transfer_allocation_context` (`tenant_id`,`company_id`,`warehouse_id`,`transfer_id`),
  KEY `idx_location_transfer_allocation_source` (`tenant_id`,`company_id`,`source_layer_id`),
  CONSTRAINT `fk_location_transfer_allocation_transfer` FOREIGN KEY (`transfer_id`) REFERENCES `inventory_location_transfer` (`id`),
  CONSTRAINT `chk_location_transfer_allocated_qty` CHECK ((`allocated_qty` > 0)),
  CONSTRAINT `chk_location_transfer_unit_cost` CHECK ((`unit_cost` > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `inventory_location_transfer_allocation`
--

LOCK TABLES `inventory_location_transfer_allocation` WRITE;
/*!40000 ALTER TABLE `inventory_location_transfer_allocation` DISABLE KEYS */;
/*!40000 ALTER TABLE `inventory_location_transfer_allocation` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `inventory_lot`
--

DROP TABLE IF EXISTS `inventory_lot`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `inventory_lot` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `item_id` bigint NOT NULL,
  `lot_code` varchar(100) NOT NULL,
  `production_date` date DEFAULT NULL,
  `expiration_date` date DEFAULT NULL,
  `notes` varchar(500) DEFAULT NULL,
  `active` tinyint(1) NOT NULL DEFAULT '1',
  `created_at` datetime DEFAULT NULL,
  `updated_at` datetime DEFAULT NULL,
  `company_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_inventory_lot_context` (`tenant_id`,`item_id`,`id`),
  UNIQUE KEY `uk_inventory_lot_item_code` (`tenant_id`,`company_id`,`item_id`,`lot_code`),
  KEY `fk_inventory_lot_item` (`item_id`),
  KEY `idx_inventory_lot_item` (`tenant_id`,`item_id`),
  KEY `idx_inventory_lot_expiration` (`tenant_id`,`expiration_date`),
  CONSTRAINT `fk_inventory_lot_company` FOREIGN KEY (`tenant_id`, `company_id`) REFERENCES `company` (`tenant_id`, `id`),
  CONSTRAINT `fk_inventory_lot_item` FOREIGN KEY (`item_id`) REFERENCES `item` (`id`),
  CONSTRAINT `fk_inventory_lot_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenant` (`id`),
  CONSTRAINT `chk_inventory_lot_dates` CHECK (((`production_date` is null) or (`expiration_date` is null) or (`production_date` <= `expiration_date`)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `inventory_lot`
--

LOCK TABLES `inventory_lot` WRITE;
/*!40000 ALTER TABLE `inventory_lot` DISABLE KEYS */;
/*!40000 ALTER TABLE `inventory_lot` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `inventory_movement`
--

DROP TABLE IF EXISTS `inventory_movement`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `inventory_movement` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `item_id` bigint NOT NULL,
  `lot_id` bigint DEFAULT NULL,
  `movement_date` date NOT NULL,
  `movement_type` varchar(30) NOT NULL,
  `causal_code` varchar(50) NOT NULL,
  `quantity` decimal(15,3) NOT NULL,
  `unit_cost` decimal(15,4) DEFAULT NULL,
  `total_cost` decimal(15,4) DEFAULT NULL,
  `reference_type` varchar(50) DEFAULT NULL,
  `reference_id` bigint DEFAULT NULL,
  `notes` varchar(1000) DEFAULT NULL,
  `reversed` bit(1) NOT NULL,
  `reversal_of_movement_id` bigint DEFAULT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  `warehouse_id` bigint DEFAULT NULL,
  `location_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_inventory_movement_reversal` (`reversal_of_movement_id`),
  KEY `idx_inv_mov_tenant_item_date` (`tenant_id`,`item_id`,`movement_date`),
  KEY `idx_inv_mov_tenant_ref` (`tenant_id`,`reference_type`,`reference_id`),
  KEY `idx_inv_mov_tenant_causal` (`tenant_id`,`causal_code`),
  KEY `idx_inventory_movement_warehouse` (`tenant_id`,`warehouse_id`,`item_id`),
  KEY `idx_inventory_movement_location` (`tenant_id`,`warehouse_id`,`location_id`),
  KEY `idx_inv_mov_tenant_company_item_date` (`tenant_id`,`company_id`,`item_id`,`movement_date`),
  KEY `idx_inv_mov_tenant_company_ref` (`tenant_id`,`company_id`,`reference_type`,`reference_id`),
  KEY `idx_inv_mov_lot_stock` (`tenant_id`,`company_id`,`warehouse_id`,`item_id`,`location_id`,`lot_id`),
  KEY `idx_inv_mov_lot_history` (`tenant_id`,`item_id`,`lot_id`,`company_id`,`movement_date`,`id`),
  CONSTRAINT `fk_inv_movement_lot_context` FOREIGN KEY (`tenant_id`, `item_id`, `lot_id`) REFERENCES `inventory_lot` (`tenant_id`, `item_id`, `id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `inventory_movement`
--

LOCK TABLES `inventory_movement` WRITE;
/*!40000 ALTER TABLE `inventory_movement` DISABLE KEYS */;
/*!40000 ALTER TABLE `inventory_movement` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `inventory_serial`
--

DROP TABLE IF EXISTS `inventory_serial`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `inventory_serial` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `item_id` bigint NOT NULL,
  `serial_number` varchar(150) NOT NULL,
  `manufacturing_date` date DEFAULT NULL,
  `expiration_date` date DEFAULT NULL,
  `notes` varchar(500) DEFAULT NULL,
  `active` tinyint(1) NOT NULL DEFAULT '1',
  `created_at` datetime DEFAULT NULL,
  `updated_at` datetime DEFAULT NULL,
  `company_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_inventory_serial_item_number` (`tenant_id`,`company_id`,`item_id`,`serial_number`),
  KEY `fk_inventory_serial_item` (`item_id`),
  KEY `idx_inventory_serial_item` (`tenant_id`,`item_id`),
  KEY `idx_inventory_serial_expiration` (`tenant_id`,`expiration_date`),
  CONSTRAINT `fk_inventory_serial_company` FOREIGN KEY (`tenant_id`, `company_id`) REFERENCES `company` (`tenant_id`, `id`),
  CONSTRAINT `fk_inventory_serial_item` FOREIGN KEY (`item_id`) REFERENCES `item` (`id`),
  CONSTRAINT `fk_inventory_serial_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenant` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `inventory_serial`
--

LOCK TABLES `inventory_serial` WRITE;
/*!40000 ALTER TABLE `inventory_serial` DISABLE KEYS */;
/*!40000 ALTER TABLE `inventory_serial` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `inventory_serial_stock`
--

DROP TABLE IF EXISTS `inventory_serial_stock`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `inventory_serial_stock` (
  `serial_id` bigint NOT NULL,
  `inbound_movement_id` bigint NOT NULL,
  `current_movement_id` bigint DEFAULT NULL,
  PRIMARY KEY (`serial_id`),
  UNIQUE KEY `uk_serial_stock_inbound` (`inbound_movement_id`),
  UNIQUE KEY `uk_serial_stock_current` (`current_movement_id`),
  CONSTRAINT `fk_serial_stock_current` FOREIGN KEY (`current_movement_id`) REFERENCES `inventory_movement` (`id`),
  CONSTRAINT `fk_serial_stock_inbound` FOREIGN KEY (`inbound_movement_id`) REFERENCES `inventory_movement` (`id`),
  CONSTRAINT `fk_serial_stock_serial` FOREIGN KEY (`serial_id`) REFERENCES `inventory_serial` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `inventory_serial_stock`
--

LOCK TABLES `inventory_serial_stock` WRITE;
/*!40000 ALTER TABLE `inventory_serial_stock` DISABLE KEYS */;
/*!40000 ALTER TABLE `inventory_serial_stock` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `invoice`
--

DROP TABLE IF EXISTS `invoice`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `invoice` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `delivery_note_id` bigint DEFAULT NULL,
  `sales_order_id` bigint DEFAULT NULL,
  `customer_id` bigint NOT NULL,
  `invoice_number` varchar(50) NOT NULL,
  `invoice_date` date NOT NULL,
  `status` varchar(30) NOT NULL,
  `currency_code` varchar(10) NOT NULL,
  `subtotal_amount` decimal(15,2) NOT NULL,
  `tax_amount` decimal(15,2) NOT NULL,
  `total_amount` decimal(15,2) NOT NULL,
  `notes` varchar(2000) DEFAULT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  `origin_type` varchar(30) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'SALES_ORDER',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_invoice_tenant_company_number` (`tenant_id`,`company_id`,`invoice_number`),
  UNIQUE KEY `uk_invoice_scope_origin_id` (`tenant_id`,`company_id`,`id`,`origin_type`),
  UNIQUE KEY `uk_invoice_tenant_company_sales_order` (`tenant_id`,`company_id`,`sales_order_id`),
  UNIQUE KEY `uk_invoice_tenant_company_delivery_note` (`tenant_id`,`company_id`,`delivery_note_id`),
  KEY `idx_invoice_tenant` (`tenant_id`),
  KEY `idx_invoice_delivery_note` (`tenant_id`,`delivery_note_id`),
  KEY `idx_invoice_sales_order` (`tenant_id`,`sales_order_id`),
  KEY `idx_invoice_customer` (`tenant_id`,`customer_id`),
  KEY `idx_invoice_date` (`tenant_id`,`invoice_date`),
  KEY `idx_invoice_company_date` (`tenant_id`,`company_id`,`invoice_date`),
  KEY `idx_invoice_company_customer` (`tenant_id`,`company_id`,`customer_id`),
  KEY `idx_invoice_company_sales_order` (`tenant_id`,`company_id`,`sales_order_id`),
  CONSTRAINT `chk_invoice_origin_document` CHECK ((((`origin_type` = _utf8mb4'SALES_ORDER') and (`sales_order_id` is not null)) or ((`origin_type` = _utf8mb4'FIXED_ASSET_SALE') and (`sales_order_id` is null) and (`delivery_note_id` is null))))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `invoice`
--

LOCK TABLES `invoice` WRITE;
/*!40000 ALTER TABLE `invoice` DISABLE KEYS */;
/*!40000 ALTER TABLE `invoice` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `invoice_line`
--

DROP TABLE IF EXISTS `invoice_line`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `invoice_line` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `invoice_id` bigint NOT NULL,
  `delivery_note_line_id` bigint DEFAULT NULL,
  `sales_order_line_id` bigint DEFAULT NULL,
  `line_no` int NOT NULL,
  `description` varchar(255) NOT NULL,
  `quantity` decimal(15,3) NOT NULL,
  `unit_of_measure` varchar(20) DEFAULT NULL,
  `unit_price` decimal(15,2) NOT NULL,
  `discount_pct` decimal(7,2) NOT NULL,
  `tax_pct` decimal(7,2) NOT NULL,
  `tax_amount` decimal(15,2) NOT NULL,
  `line_total` decimal(15,2) NOT NULL,
  `item_id` bigint DEFAULT NULL,
  `uom_id` bigint DEFAULT NULL,
  `base_uom_code` varchar(20) DEFAULT NULL,
  `conversion_factor` decimal(19,6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_invoice_line_tenant_header_id` (`tenant_id`,`invoice_id`,`id`),
  KEY `idx_invoice_line_invoice` (`tenant_id`,`invoice_id`),
  KEY `idx_invoice_line_item` (`tenant_id`,`item_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `invoice_line`
--

LOCK TABLES `invoice_line` WRITE;
/*!40000 ALTER TABLE `invoice_line` DISABLE KEYS */;
/*!40000 ALTER TABLE `invoice_line` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `item`
--

DROP TABLE IF EXISTS `item`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `item` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `code` varchar(60) NOT NULL,
  `barcode` varchar(100) DEFAULT NULL,
  `name` varchar(180) NOT NULL,
  `description` varchar(500) DEFAULT NULL,
  `item_type` varchar(20) NOT NULL,
  `base_uom_id` bigint NOT NULL,
  `tracking_type` varchar(20) NOT NULL DEFAULT 'NONE',
  `track_expiration` tinyint(1) NOT NULL DEFAULT '0',
  `active` tinyint(1) NOT NULL,
  `base_price` decimal(15,2) DEFAULT NULL,
  `purchase_price` decimal(15,2) DEFAULT NULL,
  `default_tax_pct` decimal(6,2) DEFAULT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_tenant_code` (`tenant_id`,`code`),
  KEY `idx_item_tenant_active` (`tenant_id`,`active`),
  KEY `fk_item_base_uom` (`base_uom_id`),
  CONSTRAINT `fk_item_base_uom` FOREIGN KEY (`base_uom_id`) REFERENCES `unit_of_measure` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `item`
--

LOCK TABLES `item` WRITE;
/*!40000 ALTER TABLE `item` DISABLE KEYS */;
/*!40000 ALTER TABLE `item` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `item_location_assignment`
--

DROP TABLE IF EXISTS `item_location_assignment`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `item_location_assignment` (
  `item_id` bigint NOT NULL,
  `location_id` bigint NOT NULL,
  PRIMARY KEY (`item_id`,`location_id`),
  KEY `idx_item_location_assignment_location` (`location_id`),
  CONSTRAINT `fk_item_location_assignment_item` FOREIGN KEY (`item_id`) REFERENCES `item` (`id`),
  CONSTRAINT `fk_item_location_assignment_location` FOREIGN KEY (`location_id`) REFERENCES `warehouse_location` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `item_location_assignment`
--

LOCK TABLES `item_location_assignment` WRITE;
/*!40000 ALTER TABLE `item_location_assignment` DISABLE KEYS */;
/*!40000 ALTER TABLE `item_location_assignment` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `item_uom`
--

DROP TABLE IF EXISTS `item_uom`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `item_uom` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `item_id` bigint NOT NULL,
  `uom_id` bigint NOT NULL,
  `conversion_factor` decimal(19,6) NOT NULL,
  `purchase_uom` tinyint(1) NOT NULL DEFAULT '0',
  `sales_uom` tinyint(1) NOT NULL DEFAULT '0',
  `barcode` varchar(100) DEFAULT NULL,
  `active` tinyint(1) NOT NULL DEFAULT '1',
  `created_at` datetime NOT NULL,
  `updated_at` datetime NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_uom` (`tenant_id`,`item_id`,`uom_id`),
  KEY `fk_item_uom_item` (`item_id`),
  KEY `fk_item_uom_uom` (`uom_id`),
  KEY `idx_item_uom_item` (`tenant_id`,`item_id`),
  KEY `idx_item_uom_uom` (`tenant_id`,`uom_id`),
  CONSTRAINT `fk_item_uom_item` FOREIGN KEY (`item_id`) REFERENCES `item` (`id`),
  CONSTRAINT `fk_item_uom_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenant` (`id`),
  CONSTRAINT `fk_item_uom_uom` FOREIGN KEY (`uom_id`) REFERENCES `unit_of_measure` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `item_uom`
--

LOCK TABLES `item_uom` WRITE;
/*!40000 ALTER TABLE `item_uom` DISABLE KEYS */;
/*!40000 ALTER TABLE `item_uom` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `journal_entry`
--

DROP TABLE IF EXISTS `journal_entry`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `journal_entry` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `entry_number` varchar(50) NOT NULL,
  `entry_date` date NOT NULL,
  `causal_code` varchar(40) NOT NULL,
  `description` varchar(500) NOT NULL,
  `reference_type` varchar(40) DEFAULT NULL,
  `reference_id` bigint DEFAULT NULL,
  `currency_code` varchar(3) NOT NULL,
  `total_debit` decimal(15,2) NOT NULL,
  `total_credit` decimal(15,2) NOT NULL,
  `posted` bit(1) NOT NULL,
  `notes` varchar(1000) DEFAULT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  `supplier_invoice_unique_ref` bigint GENERATED ALWAYS AS ((case when (`reference_type` = _utf8mb4'SUPPLIER_INVOICE') then `reference_id` else NULL end)) STORED,
  `supplier_credit_note_unique_ref` bigint GENERATED ALWAYS AS ((case when (`reference_type` = _utf8mb4'SUPPLIER_CREDIT_NOTE') then `reference_id` else NULL end)) STORED,
  `customer_credit_note_unique_ref` bigint GENERATED ALWAYS AS ((case when (`reference_type` = _utf8mb4'CUSTOMER_CREDIT_NOTE') then `reference_id` else NULL end)) STORED,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_journal_entry_tenant_company_number` (`tenant_id`,`company_id`,`entry_number`),
  UNIQUE KEY `uk_journal_entry_scope_id` (`tenant_id`,`company_id`,`id`),
  UNIQUE KEY `uk_journal_entry_supplier_invoice` (`tenant_id`,`company_id`,`supplier_invoice_unique_ref`),
  UNIQUE KEY `uk_journal_entry_supplier_credit_note` (`tenant_id`,`company_id`,`supplier_credit_note_unique_ref`),
  UNIQUE KEY `uk_journal_entry_customer_credit_note` (`tenant_id`,`company_id`,`customer_credit_note_unique_ref`),
  KEY `idx_journal_entry_tenant_date` (`tenant_id`,`entry_date`),
  KEY `idx_journal_entry_tenant_causal` (`tenant_id`,`causal_code`),
  KEY `idx_journal_entry_tenant_ref` (`tenant_id`,`reference_type`,`reference_id`),
  KEY `idx_journal_entry_company_date` (`tenant_id`,`company_id`,`entry_date`),
  KEY `idx_journal_entry_company_causal` (`tenant_id`,`company_id`,`causal_code`),
  KEY `idx_journal_entry_company_ref` (`tenant_id`,`company_id`,`reference_type`,`reference_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `journal_entry`
--

LOCK TABLES `journal_entry` WRITE;
/*!40000 ALTER TABLE `journal_entry` DISABLE KEYS */;
/*!40000 ALTER TABLE `journal_entry` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `journal_entry_line`
--

DROP TABLE IF EXISTS `journal_entry_line`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `journal_entry_line` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `journal_entry_id` bigint NOT NULL,
  `line_no` int NOT NULL,
  `account_id` bigint NOT NULL,
  `description` varchar(500) NOT NULL,
  `debit_amount` decimal(15,2) NOT NULL,
  `credit_amount` decimal(15,2) NOT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_journal_line_scope_id` (`tenant_id`,`company_id`,`id`),
  KEY `idx_journal_entry_line_tenant_entry` (`tenant_id`,`journal_entry_id`),
  KEY `idx_journal_entry_line_tenant_account` (`tenant_id`,`account_id`),
  KEY `idx_journal_line_company_entry` (`tenant_id`,`company_id`,`journal_entry_id`),
  KEY `idx_journal_line_company_account` (`tenant_id`,`company_id`,`account_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `journal_entry_line`
--

LOCK TABLES `journal_entry_line` WRITE;
/*!40000 ALTER TABLE `journal_entry_line` DISABLE KEYS */;
/*!40000 ALTER TABLE `journal_entry_line` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `opportunity`
--

DROP TABLE IF EXISTS `opportunity`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `opportunity` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `tenant_id` bigint NOT NULL,
  `amount` decimal(15,2) DEFAULT NULL,
  `customer_id` bigint DEFAULT NULL,
  `expected_close_date` date DEFAULT NULL,
  `lead_id` bigint DEFAULT NULL,
  `probability` int DEFAULT NULL,
  `stage_code` varchar(40) NOT NULL,
  `status` varchar(30) DEFAULT NULL,
  `title` varchar(180) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `opportunity`
--

LOCK TABLES `opportunity` WRITE;
/*!40000 ALTER TABLE `opportunity` DISABLE KEYS */;
/*!40000 ALTER TABLE `opportunity` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `payment_due`
--

DROP TABLE IF EXISTS `payment_due`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `payment_due` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `direction` varchar(20) NOT NULL,
  `party_type` varchar(20) NOT NULL,
  `party_id` bigint NOT NULL,
  `document_number` varchar(50) NOT NULL,
  `document_date` date NOT NULL,
  `due_date` date NOT NULL,
  `reference_type` varchar(40) NOT NULL,
  `reference_id` bigint NOT NULL,
  `currency_code` varchar(3) NOT NULL,
  `gross_amount` decimal(15,2) NOT NULL,
  `paid_amount` decimal(15,2) NOT NULL,
  `compensated_amount` decimal(15,2) NOT NULL DEFAULT '0.00',
  `open_amount` decimal(15,2) NOT NULL,
  `status` varchar(30) NOT NULL,
  `notes` varchar(1000) DEFAULT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_payment_due_company_reference` (`tenant_id`,`company_id`,`reference_type`,`reference_id`),
  UNIQUE KEY `uk_payment_due_tenant_company_id` (`tenant_id`,`company_id`,`id`),
  KEY `idx_payment_due_tenant_due_date` (`tenant_id`,`due_date`),
  KEY `idx_payment_due_tenant_direction_status` (`tenant_id`,`direction`,`status`),
  KEY `idx_payment_due_tenant_ref` (`tenant_id`,`reference_type`,`reference_id`),
  CONSTRAINT `chk_payment_due_compensated_nonnegative` CHECK ((`compensated_amount` >= 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `payment_due`
--

LOCK TABLES `payment_due` WRITE;
/*!40000 ALTER TABLE `payment_due` DISABLE KEYS */;
/*!40000 ALTER TABLE `payment_due` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `payment_due_transaction`
--

DROP TABLE IF EXISTS `payment_due_transaction`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `payment_due_transaction` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `payment_due_id` bigint NOT NULL,
  `transaction_date` date NOT NULL,
  `amount` decimal(15,2) NOT NULL,
  `direction` varchar(20) NOT NULL,
  `notes` varchar(1000) DEFAULT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_due_tx_tenant_due` (`tenant_id`,`payment_due_id`),
  KEY `idx_due_tx_tenant_date` (`tenant_id`,`transaction_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `payment_due_transaction`
--

LOCK TABLES `payment_due_transaction` WRITE;
/*!40000 ALTER TABLE `payment_due_transaction` DISABLE KEYS */;
/*!40000 ALTER TABLE `payment_due_transaction` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `payment_reminder`
--

DROP TABLE IF EXISTS `payment_reminder`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `payment_reminder` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `tenant_id` bigint NOT NULL,
  `channel` varchar(30) NOT NULL,
  `payment_schedule_id` bigint NOT NULL,
  `sent_at` datetime(6) DEFAULT NULL,
  `status` varchar(30) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `payment_reminder`
--

LOCK TABLES `payment_reminder` WRITE;
/*!40000 ALTER TABLE `payment_reminder` DISABLE KEYS */;
/*!40000 ALTER TABLE `payment_reminder` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `payment_schedule`
--

DROP TABLE IF EXISTS `payment_schedule`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `payment_schedule` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `tenant_id` bigint NOT NULL,
  `amount` decimal(15,2) NOT NULL,
  `customer_id` bigint DEFAULT NULL,
  `direction` varchar(20) NOT NULL,
  `document_id` bigint NOT NULL,
  `document_type` varchar(80) NOT NULL,
  `due_date` date NOT NULL,
  `status` varchar(30) NOT NULL,
  `supplier_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `payment_schedule`
--

LOCK TABLES `payment_schedule` WRITE;
/*!40000 ALTER TABLE `payment_schedule` DISABLE KEYS */;
/*!40000 ALTER TABLE `payment_schedule` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `payment_transaction`
--

DROP TABLE IF EXISTS `payment_transaction`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `payment_transaction` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `direction` varchar(10) NOT NULL,
  `counterparty_type` varchar(20) NOT NULL,
  `counterparty_id` bigint NOT NULL,
  `payment_due_id` bigint NOT NULL,
  `document_type` varchar(50) DEFAULT NULL,
  `document_id` bigint DEFAULT NULL,
  `payment_date` date NOT NULL,
  `amount` decimal(15,2) NOT NULL,
  `payment_method` varchar(30) DEFAULT NULL,
  `reference` varchar(100) DEFAULT NULL,
  `notes` varchar(1000) DEFAULT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  `journal_entry_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_payment_tx_tenant_due` (`tenant_id`,`payment_due_id`),
  KEY `idx_payment_tx_tenant_date` (`tenant_id`,`payment_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `payment_transaction`
--

LOCK TABLES `payment_transaction` WRITE;
/*!40000 ALTER TABLE `payment_transaction` DISABLE KEYS */;
/*!40000 ALTER TABLE `payment_transaction` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `permission`
--

DROP TABLE IF EXISTS `permission`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `permission` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `code` varchar(120) NOT NULL,
  `module_code` varchar(120) NOT NULL,
  `description` varchar(200) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_at` datetime NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `code` (`code`),
  UNIQUE KEY `uc_c533d6f945e3cc91db5f05576` (`code`),
  UNIQUE KEY `UKa7ujv987la0i7a0o91ueevchc` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `permission`
--

LOCK TABLES `permission` WRITE;
/*!40000 ALTER TABLE `permission` DISABLE KEYS */;
/*!40000 ALTER TABLE `permission` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `persistent_logins`
--

DROP TABLE IF EXISTS `persistent_logins`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `persistent_logins` (
  `username` varchar(64) NOT NULL,
  `series` varchar(64) NOT NULL,
  `token` varchar(64) NOT NULL,
  `last_used` timestamp NOT NULL,
  PRIMARY KEY (`series`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `persistent_logins`
--

LOCK TABLES `persistent_logins` WRITE;
/*!40000 ALTER TABLE `persistent_logins` DISABLE KEYS */;
/*!40000 ALTER TABLE `persistent_logins` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `purchase_order`
--

DROP TABLE IF EXISTS `purchase_order`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `purchase_order` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `order_number` varchar(50) NOT NULL,
  `order_date` date NOT NULL,
  `expected_delivery_date` date DEFAULT NULL,
  `supplier_id` bigint NOT NULL,
  `status` varchar(30) NOT NULL,
  `currency_code` varchar(3) NOT NULL,
  `notes` varchar(1000) DEFAULT NULL,
  `subtotal_amount` decimal(15,2) NOT NULL,
  `tax_amount` decimal(15,2) NOT NULL,
  `total_amount` decimal(15,2) NOT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_purchase_order_tenant_company_number` (`tenant_id`,`company_id`,`order_number`),
  KEY `idx_purchase_order_tenant_supplier` (`tenant_id`,`supplier_id`),
  KEY `idx_purchase_order_tenant_status` (`tenant_id`,`status`),
  KEY `FK4traogu3jriq9u7e8rvm86k7i` (`supplier_id`),
  CONSTRAINT `FK4traogu3jriq9u7e8rvm86k7i` FOREIGN KEY (`supplier_id`) REFERENCES `supplier` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `purchase_order`
--

LOCK TABLES `purchase_order` WRITE;
/*!40000 ALTER TABLE `purchase_order` DISABLE KEYS */;
/*!40000 ALTER TABLE `purchase_order` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `purchase_order_line`
--

DROP TABLE IF EXISTS `purchase_order_line`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `purchase_order_line` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `purchase_order_id` bigint NOT NULL,
  `line_no` int NOT NULL,
  `item_id` bigint DEFAULT NULL,
  `uom_id` bigint DEFAULT NULL,
  `conversion_factor` decimal(19,6) DEFAULT NULL,
  `description` varchar(500) NOT NULL,
  `quantity` decimal(15,3) NOT NULL,
  `unit_price` decimal(15,2) NOT NULL,
  `discount_pct` decimal(6,2) NOT NULL,
  `tax_pct` decimal(6,2) NOT NULL,
  `line_subtotal` decimal(15,2) NOT NULL,
  `tax_amount` decimal(15,2) NOT NULL,
  `line_total` decimal(15,2) NOT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_purchase_order_line_order` (`tenant_id`,`purchase_order_id`),
  KEY `idx_purchase_order_line_item` (`tenant_id`,`item_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `purchase_order_line`
--

LOCK TABLES `purchase_order_line` WRITE;
/*!40000 ALTER TABLE `purchase_order_line` DISABLE KEYS */;
/*!40000 ALTER TABLE `purchase_order_line` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `quote`
--

DROP TABLE IF EXISTS `quote`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `quote` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `customer_id` bigint NOT NULL,
  `quote_number` varchar(50) NOT NULL,
  `quote_date` date NOT NULL,
  `valid_until` date NOT NULL,
  `status` varchar(30) NOT NULL,
  `currency_code` varchar(3) NOT NULL,
  `subtotal_amount` decimal(15,2) NOT NULL,
  `tax_amount` decimal(15,2) NOT NULL,
  `total_amount` decimal(15,2) NOT NULL,
  `notes` longtext,
  `created_at` datetime NOT NULL,
  `updated_at` datetime NOT NULL,
  `company_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_quote_tenant_company_number` (`tenant_id`,`company_id`,`quote_number`),
  KEY `fk_quote_customer` (`customer_id`),
  KEY `idx_quote_company_date` (`tenant_id`,`company_id`,`quote_date`),
  KEY `idx_quote_company_customer` (`tenant_id`,`company_id`,`customer_id`),
  KEY `idx_quote_company_status` (`tenant_id`,`company_id`,`status`),
  CONSTRAINT `fk_quote_customer` FOREIGN KEY (`customer_id`) REFERENCES `customer` (`id`),
  CONSTRAINT `fk_quote_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenant` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `quote`
--

LOCK TABLES `quote` WRITE;
/*!40000 ALTER TABLE `quote` DISABLE KEYS */;
/*!40000 ALTER TABLE `quote` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `quote_line`
--

DROP TABLE IF EXISTS `quote_line`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `quote_line` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `quote_id` bigint NOT NULL,
  `line_no` int NOT NULL,
  `description` varchar(255) NOT NULL,
  `quantity` decimal(15,3) NOT NULL,
  `unit_of_measure` varchar(20) DEFAULT NULL,
  `unit_price` decimal(15,2) NOT NULL,
  `discount_pct` decimal(5,2) DEFAULT NULL,
  `tax_pct` decimal(5,2) DEFAULT NULL,
  `line_total` decimal(15,2) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_at` datetime NOT NULL,
  `gross_amount` decimal(15,2) DEFAULT NULL,
  `discount_amount` decimal(15,2) DEFAULT NULL,
  `tax_amount` decimal(15,2) DEFAULT NULL,
  `item_id` bigint DEFAULT NULL,
  `uom_id` bigint DEFAULT NULL,
  `base_uom_code` varchar(20) DEFAULT NULL,
  `conversion_factor` decimal(19,6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `fk_quote_line_quote` (`quote_id`),
  KEY `idx_quote_line_item` (`tenant_id`,`item_id`),
  KEY `idx_quote_line_company_quote` (`tenant_id`,`company_id`,`quote_id`),
  KEY `idx_quote_line_company_item` (`tenant_id`,`company_id`,`item_id`),
  CONSTRAINT `fk_quote_line_quote` FOREIGN KEY (`quote_id`) REFERENCES `quote` (`id`),
  CONSTRAINT `fk_quote_line_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenant` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `quote_line`
--

LOCK TABLES `quote_line` WRITE;
/*!40000 ALTER TABLE `quote_line` DISABLE KEYS */;
/*!40000 ALTER TABLE `quote_line` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `role`
--

DROP TABLE IF EXISTS `role`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `role` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `tenant_id` bigint NOT NULL,
  `code` varchar(80) NOT NULL,
  `name` varchar(120) NOT NULL,
  `system_role` bit(1) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKovol9h33vyoplw60gaob71gpl` (`tenant_id`,`code`)
) ENGINE=InnoDB AUTO_INCREMENT=21 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `role`
--

LOCK TABLES `role` WRITE;
/*!40000 ALTER TABLE `role` DISABLE KEYS */;
/*!40000 ALTER TABLE `role` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `role_permission`
--

DROP TABLE IF EXISTS `role_permission`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `role_permission` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `tenant_id` bigint NOT NULL,
  `permission_id` bigint NOT NULL,
  `role_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKkys381ujcmew5eo3f86ncefps` (`tenant_id`,`role_id`,`permission_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `role_permission`
--

LOCK TABLES `role_permission` WRITE;
/*!40000 ALTER TABLE `role_permission` DISABLE KEYS */;
/*!40000 ALTER TABLE `role_permission` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sales_order`
--

DROP TABLE IF EXISTS `sales_order`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sales_order` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `customer_id` bigint NOT NULL,
  `quote_id` bigint DEFAULT NULL,
  `order_number` varchar(50) NOT NULL,
  `order_date` date NOT NULL,
  `status` varchar(30) NOT NULL,
  `currency_code` varchar(3) NOT NULL,
  `total_amount` decimal(15,2) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_at` datetime NOT NULL,
  `subtotal_amount` decimal(15,2) DEFAULT NULL,
  `tax_amount` decimal(15,2) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sales_order_tenant_company_number` (`tenant_id`,`company_id`,`order_number`),
  KEY `fk_order_customer` (`customer_id`),
  KEY `fk_order_quote` (`quote_id`),
  KEY `idx_sales_order_company_date` (`tenant_id`,`company_id`,`order_date`),
  KEY `idx_sales_order_company_customer` (`tenant_id`,`company_id`,`customer_id`),
  KEY `idx_sales_order_company_quote` (`tenant_id`,`company_id`,`quote_id`),
  CONSTRAINT `fk_order_customer` FOREIGN KEY (`customer_id`) REFERENCES `customer` (`id`),
  CONSTRAINT `fk_order_quote` FOREIGN KEY (`quote_id`) REFERENCES `quote` (`id`),
  CONSTRAINT `fk_order_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenant` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sales_order`
--

LOCK TABLES `sales_order` WRITE;
/*!40000 ALTER TABLE `sales_order` DISABLE KEYS */;
/*!40000 ALTER TABLE `sales_order` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sales_order_line`
--

DROP TABLE IF EXISTS `sales_order_line`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sales_order_line` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `sales_order_id` bigint NOT NULL,
  `line_no` int NOT NULL,
  `description` varchar(255) NOT NULL,
  `quantity` decimal(15,3) NOT NULL,
  `unit_of_measure` varchar(20) DEFAULT NULL,
  `unit_price` decimal(15,2) NOT NULL,
  `line_total` decimal(15,2) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_at` datetime NOT NULL,
  `discount_pct` decimal(15,2) DEFAULT NULL,
  `tax_pct` decimal(15,2) DEFAULT NULL,
  `tax_amount` decimal(15,2) DEFAULT NULL,
  `item_id` bigint DEFAULT NULL,
  `uom_id` bigint DEFAULT NULL,
  `base_uom_code` varchar(20) DEFAULT NULL,
  `conversion_factor` decimal(19,6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `fk_order_line_order` (`sales_order_id`),
  KEY `idx_sales_order_line_item` (`tenant_id`,`item_id`),
  KEY `idx_sales_order_line_company_order` (`tenant_id`,`company_id`,`sales_order_id`),
  KEY `idx_sales_order_line_company_item` (`tenant_id`,`company_id`,`item_id`),
  CONSTRAINT `fk_order_line_order` FOREIGN KEY (`sales_order_id`) REFERENCES `sales_order` (`id`),
  CONSTRAINT `fk_order_line_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenant` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sales_order_line`
--

LOCK TABLES `sales_order_line` WRITE;
/*!40000 ALTER TABLE `sales_order_line` DISABLE KEYS */;
/*!40000 ALTER TABLE `sales_order_line` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `supplier`
--

DROP TABLE IF EXISTS `supplier`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `supplier` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `code` varchar(60) NOT NULL,
  `name` varchar(180) NOT NULL,
  `vat_number` varchar(40) DEFAULT NULL,
  `tax_code` varchar(40) DEFAULT NULL,
  `email` varchar(180) DEFAULT NULL,
  `phone` varchar(60) DEFAULT NULL,
  `address_line` varchar(255) DEFAULT NULL,
  `city` varchar(120) DEFAULT NULL,
  `postal_code` varchar(20) DEFAULT NULL,
  `province` varchar(20) DEFAULT NULL,
  `country_code` varchar(2) DEFAULT NULL,
  `notes` varchar(1000) DEFAULT NULL,
  `active` tinyint(1) NOT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_supplier_tenant_code` (`tenant_id`,`code`),
  KEY `idx_supplier_tenant_name` (`tenant_id`,`name`),
  KEY `idx_supplier_tenant_active` (`tenant_id`,`active`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `supplier`
--

LOCK TABLES `supplier` WRITE;
/*!40000 ALTER TABLE `supplier` DISABLE KEYS */;
/*!40000 ALTER TABLE `supplier` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `supplier_credit_note_compensation`
--

DROP TABLE IF EXISTS `supplier_credit_note_compensation`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `supplier_credit_note_compensation` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `credit_note_financial_position_id` bigint NOT NULL,
  `payment_due_id` bigint NOT NULL,
  `operation_key` varchar(100) NOT NULL,
  `compensation_date` date NOT NULL,
  `amount` decimal(15,2) NOT NULL,
  `notes` varchar(1000) DEFAULT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_scn_compensation_operation` (`tenant_id`,`company_id`,`operation_key`),
  KEY `idx_scn_compensation_position` (`tenant_id`,`company_id`,`credit_note_financial_position_id`),
  KEY `idx_scn_compensation_due` (`tenant_id`,`company_id`,`payment_due_id`),
  KEY `idx_scn_compensation_date` (`tenant_id`,`company_id`,`compensation_date`),
  CONSTRAINT `fk_scn_compensation_due` FOREIGN KEY (`tenant_id`, `company_id`, `payment_due_id`) REFERENCES `payment_due` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `fk_scn_compensation_position` FOREIGN KEY (`tenant_id`, `company_id`, `credit_note_financial_position_id`) REFERENCES `credit_note_financial_position` (`tenant_id`, `company_id`, `id`),
  CONSTRAINT `chk_scn_compensation_amount` CHECK ((`amount` > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `supplier_credit_note_compensation`
--

LOCK TABLES `supplier_credit_note_compensation` WRITE;
/*!40000 ALTER TABLE `supplier_credit_note_compensation` DISABLE KEYS */;
/*!40000 ALTER TABLE `supplier_credit_note_compensation` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `supplier_invoice`
--

DROP TABLE IF EXISTS `supplier_invoice`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `supplier_invoice` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `invoice_number` varchar(50) NOT NULL,
  `invoice_date` date NOT NULL,
  `supplier_id` bigint NOT NULL,
  `goods_receipt_id` bigint NOT NULL,
  `purchase_order_id` bigint NOT NULL,
  `status` varchar(30) NOT NULL,
  `currency_code` varchar(3) NOT NULL,
  `notes` varchar(1000) DEFAULT NULL,
  `subtotal_amount` decimal(15,2) NOT NULL,
  `tax_amount` decimal(15,2) NOT NULL,
  `total_amount` decimal(15,2) NOT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_supplier_invoice_tenant_company_number` (`tenant_id`,`company_id`,`invoice_number`),
  UNIQUE KEY `uk_supplier_invoice_company_receipt` (`tenant_id`,`company_id`,`goods_receipt_id`),
  KEY `idx_supplier_invoice_supplier` (`tenant_id`,`supplier_id`),
  KEY `idx_supplier_invoice_receipt` (`tenant_id`,`goods_receipt_id`),
  KEY `idx_supplier_invoice_tenant_company` (`tenant_id`,`company_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `supplier_invoice`
--

LOCK TABLES `supplier_invoice` WRITE;
/*!40000 ALTER TABLE `supplier_invoice` DISABLE KEYS */;
/*!40000 ALTER TABLE `supplier_invoice` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `supplier_invoice_line`
--

DROP TABLE IF EXISTS `supplier_invoice_line`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `supplier_invoice_line` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `supplier_invoice_id` bigint NOT NULL,
  `line_no` int NOT NULL,
  `item_id` bigint DEFAULT NULL,
  `description` varchar(500) NOT NULL,
  `quantity` decimal(15,3) NOT NULL,
  `unit_price` decimal(15,2) NOT NULL,
  `discount_pct` decimal(6,2) NOT NULL,
  `tax_pct` decimal(6,2) NOT NULL,
  `line_subtotal` decimal(15,2) NOT NULL,
  `tax_amount` decimal(15,2) NOT NULL,
  `line_total` decimal(15,2) NOT NULL,
  `created_at` timestamp NOT NULL,
  `updated_at` timestamp NOT NULL,
  `uom_id` bigint DEFAULT NULL,
  `uom_code` varchar(20) DEFAULT NULL,
  `base_uom_code` varchar(20) DEFAULT NULL,
  `conversion_factor` decimal(19,6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_supplier_invoice_line_invoice` (`tenant_id`,`supplier_invoice_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `supplier_invoice_line`
--

LOCK TABLES `supplier_invoice_line` WRITE;
/*!40000 ALTER TABLE `supplier_invoice_line` DISABLE KEYS */;
/*!40000 ALTER TABLE `supplier_invoice_line` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `tenant`
--

DROP TABLE IF EXISTS `tenant`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `tenant` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(120) NOT NULL,
  `slug` varchar(120) NOT NULL,
  `email` varchar(180) NOT NULL,
  `status` varchar(30) NOT NULL,
  `default_locale` varchar(10) NOT NULL DEFAULT 'it',
  `default_currency` varchar(3) NOT NULL DEFAULT 'EUR',
  `created_at` datetime NOT NULL,
  `updated_at` datetime NOT NULL,
  `inventory_valuation_method` varchar(20) NOT NULL DEFAULT 'FIFO',
  `subscription_active` tinyint(1) NOT NULL DEFAULT '0',
  `subscription_status` varchar(30) DEFAULT 'PENDING',
  `subscription_plan` varchar(50) DEFAULT 'PROFESSIONAL',
  PRIMARY KEY (`id`),
  UNIQUE KEY `slug` (`slug`),
  UNIQUE KEY `email` (`email`),
  UNIQUE KEY `uc_tenant_email` (`email`),
  UNIQUE KEY `uc_tenant_slug` (`slug`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `tenant`
--

LOCK TABLES `tenant` WRITE;
/*!40000 ALTER TABLE `tenant` DISABLE KEYS */;
/*!40000 ALTER TABLE `tenant` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `tenant_module`
--

DROP TABLE IF EXISTS `tenant_module`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `tenant_module` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `enabled` bit(1) NOT NULL,
  `module_code` varchar(50) NOT NULL,
  `plan_code` varchar(50) DEFAULT NULL,
  `tenant_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKal5y9mntq5g5ntoivg1gx4xe1` (`tenant_id`,`module_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `tenant_module`
--

LOCK TABLES `tenant_module` WRITE;
/*!40000 ALTER TABLE `tenant_module` DISABLE KEYS */;
/*!40000 ALTER TABLE `tenant_module` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `unit_of_measure`
--

DROP TABLE IF EXISTS `unit_of_measure`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `unit_of_measure` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `code` varchar(20) NOT NULL,
  `name` varchar(100) NOT NULL,
  `symbol` varchar(20) NOT NULL,
  `dimension` varchar(30) NOT NULL,
  `decimal_places` int NOT NULL DEFAULT '0',
  `active` tinyint(1) NOT NULL DEFAULT '1',
  `created_at` datetime NOT NULL,
  `updated_at` datetime NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_uom_tenant_code` (`tenant_id`,`code`),
  KEY `idx_uom_tenant_active` (`tenant_id`,`active`),
  KEY `idx_uom_tenant_dimension` (`tenant_id`,`dimension`),
  CONSTRAINT `fk_uom_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenant` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=9 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `unit_of_measure`
--

LOCK TABLES `unit_of_measure` WRITE;
/*!40000 ALTER TABLE `unit_of_measure` DISABLE KEYS */;
/*!40000 ALTER TABLE `unit_of_measure` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `user_company_access`
--

DROP TABLE IF EXISTS `user_company_access`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `user_company_access` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_at` datetime NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_company_access` (`tenant_id`,`user_id`,`company_id`),
  KEY `fk_uca_user` (`user_id`),
  KEY `fk_uca_company` (`company_id`),
  KEY `idx_uca_user` (`tenant_id`,`user_id`),
  KEY `idx_uca_company` (`tenant_id`,`company_id`),
  CONSTRAINT `fk_uca_company` FOREIGN KEY (`company_id`) REFERENCES `company` (`id`),
  CONSTRAINT `fk_uca_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenant` (`id`),
  CONSTRAINT `fk_uca_user` FOREIGN KEY (`user_id`) REFERENCES `app_user` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `user_company_access`
--

LOCK TABLES `user_company_access` WRITE;
/*!40000 ALTER TABLE `user_company_access` DISABLE KEYS */;
/*!40000 ALTER TABLE `user_company_access` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `user_role`
--

DROP TABLE IF EXISTS `user_role`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `user_role` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `tenant_id` bigint NOT NULL,
  `role_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKqrde1ctbh1u3xtshpr1sxouuq` (`tenant_id`,`user_id`,`role_id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `user_role`
--

LOCK TABLES `user_role` WRITE;
/*!40000 ALTER TABLE `user_role` DISABLE KEYS */;
/*!40000 ALTER TABLE `user_role` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `warehouse`
--

DROP TABLE IF EXISTS `warehouse`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `warehouse` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `code` varchar(30) NOT NULL,
  `name` varchar(180) NOT NULL,
  `description` varchar(500) DEFAULT NULL,
  `warehouse_type` varchar(30) NOT NULL DEFAULT 'PHYSICAL',
  `allow_negative_stock` tinyint(1) NOT NULL DEFAULT '0',
  `active` tinyint(1) NOT NULL DEFAULT '1',
  `created_at` datetime DEFAULT NULL,
  `updated_at` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_warehouse_company_code` (`tenant_id`,`company_id`,`code`),
  KEY `fk_warehouse_company` (`company_id`),
  KEY `idx_warehouse_company_active` (`tenant_id`,`company_id`,`active`),
  CONSTRAINT `fk_warehouse_company` FOREIGN KEY (`company_id`) REFERENCES `company` (`id`),
  CONSTRAINT `fk_warehouse_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenant` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `warehouse`
--

LOCK TABLES `warehouse` WRITE;
/*!40000 ALTER TABLE `warehouse` DISABLE KEYS */;
/*!40000 ALTER TABLE `warehouse` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `warehouse_location`
--

DROP TABLE IF EXISTS `warehouse_location`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `warehouse_location` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tenant_id` bigint NOT NULL,
  `warehouse_id` bigint NOT NULL,
  `parent_location_id` bigint DEFAULT NULL,
  `code` varchar(50) NOT NULL,
  `name` varchar(180) NOT NULL,
  `location_type` varchar(30) NOT NULL DEFAULT 'STORAGE',
  `barcode` varchar(100) DEFAULT NULL,
  `active` tinyint(1) NOT NULL DEFAULT '1',
  `created_at` datetime DEFAULT NULL,
  `updated_at` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_warehouse_location_code` (`tenant_id`,`warehouse_id`,`code`),
  KEY `fk_location_warehouse` (`warehouse_id`),
  KEY `fk_location_parent` (`parent_location_id`),
  KEY `idx_warehouse_location_parent` (`tenant_id`,`warehouse_id`,`parent_location_id`),
  KEY `idx_warehouse_location_active` (`tenant_id`,`warehouse_id`,`active`),
  CONSTRAINT `fk_location_parent` FOREIGN KEY (`parent_location_id`) REFERENCES `warehouse_location` (`id`),
  CONSTRAINT `fk_location_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenant` (`id`),
  CONSTRAINT `fk_location_warehouse` FOREIGN KEY (`warehouse_id`) REFERENCES `warehouse` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `warehouse_location`
--

LOCK TABLES `warehouse_location` WRITE;
/*!40000 ALTER TABLE `warehouse_location` DISABLE KEYS */;
/*!40000 ALTER TABLE `warehouse_location` ENABLE KEYS */;
UNLOCK TABLES;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-12-26 19:10:26
