-- MySQL dump 10.13  Distrib 8.0.45, for macos15 (arm64)
--
-- Host: localhost    Database: gestiva_test_2
-- ------------------------------------------------------
-- Server version	8.0.45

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
  KEY `idx_account_tenant_type` (`tenant_id`,`account_type`),
  KEY `idx_account_tenant_active` (`tenant_id`,`active`)
) ENGINE=InnoDB AUTO_INCREMENT=248 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `account`
--

LOCK TABLES `account` WRITE;
/*!40000 ALTER TABLE `account` DISABLE KEYS */;
INSERT INTO `account` VALUES (210,3,3,'1000','Attività','ASSET','DEBIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-11-28 03:58:44','2026-11-28 03:58:44'),(211,3,3,'1100','Disponibilità liquide','ASSET','DEBIT',210,2,_binary '\0',_binary '',_binary '',NULL,'2026-11-28 03:58:44','2026-11-28 03:58:44'),(212,3,3,'1110','Cassa','ASSET','DEBIT',211,3,_binary '',_binary '',_binary '',NULL,'2026-11-28 03:58:44','2026-11-28 03:58:44'),(213,3,3,'1120','Banca','ASSET','DEBIT',211,3,_binary '',_binary '',_binary '',NULL,'2026-11-28 03:58:44','2026-11-28 03:58:44'),(214,3,3,'1200','Crediti commerciali','ASSET','DEBIT',210,2,_binary '\0',_binary '',_binary '',NULL,'2026-11-28 03:58:44','2026-11-28 03:58:44'),(215,3,3,'1210','Crediti verso clienti','ASSET','DEBIT',214,3,_binary '',_binary '',_binary '',NULL,'2026-11-28 03:58:44','2026-11-28 03:58:44'),(216,3,3,'2000','Passività','LIABILITY','CREDIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-11-28 03:58:44','2026-11-28 03:58:44'),(217,3,3,'2100','Debiti commerciali','LIABILITY','CREDIT',216,2,_binary '\0',_binary '',_binary '',NULL,'2026-11-28 03:58:44','2026-11-28 03:58:44'),(218,3,3,'2110','Debiti verso fornitori','LIABILITY','CREDIT',217,3,_binary '',_binary '',_binary '',NULL,'2026-11-28 03:58:44','2026-11-28 03:58:44'),(219,3,3,'2200','Debiti tributari','LIABILITY','CREDIT',216,2,_binary '\0',_binary '',_binary '',NULL,'2026-11-28 03:58:44','2026-11-28 03:58:44'),(220,3,3,'2210','IVA a debito','LIABILITY','CREDIT',219,3,_binary '',_binary '',_binary '',NULL,'2026-11-28 03:58:44','2026-11-28 03:58:44'),(221,3,3,'2220','IVA a credito','ASSET','DEBIT',210,2,_binary '',_binary '',_binary '',NULL,'2026-11-28 03:58:44','2026-11-28 03:58:44'),(222,3,3,'3000','Patrimonio netto','EQUITY','CREDIT',NULL,1,_binary '',_binary '',_binary '',NULL,'2026-11-28 03:58:44','2026-11-28 03:58:44'),(223,3,3,'4000','Ricavi','REVENUE','CREDIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-11-28 03:58:44','2026-11-28 03:58:44'),(224,3,3,'4100','Ricavi da vendite','REVENUE','CREDIT',223,2,_binary '',_binary '',_binary '',NULL,'2026-11-28 03:58:44','2026-11-28 03:58:44'),(225,3,3,'5000','Costi','COST','DEBIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-11-28 03:58:44','2026-11-28 03:58:44'),(226,3,3,'5100','Acquisti merci','COST','DEBIT',225,2,_binary '',_binary '',_binary '',NULL,'2026-11-28 03:58:44','2026-11-28 03:58:44'),(227,3,3,'5200','Costi per servizi','COST','DEBIT',225,2,_binary '',_binary '',_binary '',NULL,'2026-11-28 03:58:44','2026-11-28 03:58:44'),(228,3,3,'5300','Spese bancarie','COST','DEBIT',225,2,_binary '',_binary '',_binary '',NULL,'2026-11-28 03:58:44','2026-11-28 03:58:44'),(229,3,4,'1000','Attività','ASSET','DEBIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-11-28 07:51:06','2026-11-28 07:51:06'),(230,3,4,'1100','Disponibilità liquide','ASSET','DEBIT',229,2,_binary '\0',_binary '',_binary '',NULL,'2026-11-28 07:51:06','2026-11-28 07:51:06'),(231,3,4,'1110','Cassa','ASSET','DEBIT',230,3,_binary '',_binary '',_binary '',NULL,'2026-11-28 07:51:06','2026-11-28 07:51:06'),(232,3,4,'1120','Banca','ASSET','DEBIT',230,3,_binary '',_binary '',_binary '',NULL,'2026-11-28 07:51:06','2026-11-28 07:51:06'),(233,3,4,'1200','Crediti commerciali','ASSET','DEBIT',229,2,_binary '\0',_binary '',_binary '',NULL,'2026-11-28 07:51:06','2026-11-28 07:51:06'),(234,3,4,'1210','Crediti verso clienti','ASSET','DEBIT',233,3,_binary '',_binary '',_binary '',NULL,'2026-11-28 07:51:06','2026-11-28 07:51:06'),(235,3,4,'2000','Passività','LIABILITY','CREDIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-11-28 07:51:06','2026-11-28 07:51:06'),(236,3,4,'2100','Debiti commerciali','LIABILITY','CREDIT',235,2,_binary '\0',_binary '',_binary '',NULL,'2026-11-28 07:51:06','2026-11-28 07:51:06'),(237,3,4,'2110','Debiti verso fornitori','LIABILITY','CREDIT',236,3,_binary '',_binary '',_binary '',NULL,'2026-11-28 07:51:06','2026-11-28 07:51:06'),(238,3,4,'2200','Debiti tributari','LIABILITY','CREDIT',235,2,_binary '\0',_binary '',_binary '',NULL,'2026-11-28 07:51:06','2026-11-28 07:51:06'),(239,3,4,'2210','IVA a debito','LIABILITY','CREDIT',238,3,_binary '',_binary '',_binary '',NULL,'2026-11-28 07:51:06','2026-11-28 07:51:06'),(240,3,4,'2220','IVA a credito','ASSET','DEBIT',229,2,_binary '',_binary '',_binary '',NULL,'2026-11-28 07:51:06','2026-11-28 07:51:06'),(241,3,4,'3000','Patrimonio netto','EQUITY','CREDIT',NULL,1,_binary '',_binary '',_binary '',NULL,'2026-11-28 07:51:06','2026-11-28 07:51:06'),(242,3,4,'4000','Ricavi','REVENUE','CREDIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-11-28 07:51:06','2026-11-28 07:51:06'),(243,3,4,'4100','Ricavi da vendite','REVENUE','CREDIT',242,2,_binary '',_binary '',_binary '',NULL,'2026-11-28 07:51:06','2026-11-28 07:51:06'),(244,3,4,'5000','Costi','COST','DEBIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-11-28 07:51:06','2026-11-28 07:51:06'),(245,3,4,'5100','Acquisti merci','COST','DEBIT',244,2,_binary '',_binary '',_binary '',NULL,'2026-11-28 07:51:06','2026-11-28 07:51:06'),(246,3,4,'5200','Costi per servizi','COST','DEBIT',244,2,_binary '',_binary '',_binary '',NULL,'2026-11-28 07:51:06','2026-11-28 07:51:06'),(247,3,4,'5300','Spese bancarie','COST','DEBIT',244,2,_binary '',_binary '',_binary '',NULL,'2026-11-28 07:51:06','2026-11-28 07:51:06');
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
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `app_user`
--

LOCK TABLES `app_user` WRITE;
/*!40000 ALTER TABLE `app_user` DISABLE KEYS */;
INSERT INTO `app_user` VALUES (2,3,'Marco','Albasini','malbasini@gmail.com','$2a$10$9Oqo.FoF8hu76BeBdozQfuk4zikSiwfQTHBoeBQOJCI0yVuX8q4Ci','ACTIVE',_binary '','it','2026-11-28 04:58:45','2026-11-28 04:58:45'),(3,3,'Alessandra','Albasini','alessandra.albasini@hotmail.it','$2a$10$g/sTEP5569h1F6E1cLjxouTX2TtsVmPN0U8Z2vcihgGaCtQF38eTK','ACTIVE',_binary '\0','it','2026-11-28 06:02:12','2026-11-28 06:02:12');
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
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `company`
--

LOCK TABLES `company` WRITE;
/*!40000 ALTER TABLE `company` DISABLE KEYS */;
INSERT INTO `company` VALUES (3,3,'MAIN','Azienda Demo','Azienda Demo S.P.A.','IT0984327898','LBSMRC69A04F457F','marco.albasini@pec.it','3311675741','https://app.vercert.org','Via della fontana 24','05026','Montecastrilli','TR','IT','EUR','it',1,'2026-11-28 04:58:44','2026-11-28 05:07:42'),(4,3,'SOCIETÀ DEMO GESTIVA V2','Società Collaudo Gestiva V2',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'IT','EUR','it',1,'2026-11-28 08:51:06','2026-11-28 08:51:06');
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
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `company_settings`
--

LOCK TABLES `company_settings` WRITE;
/*!40000 ALTER TABLE `company_settings` DISABLE KEYS */;
INSERT INTO `company_settings` VALUES (3,3,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,22.00,30,30,'2026-11-28 03:58:44','2026-11-28 04:58:44.376889',3),(4,3,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,22.00,30,30,'2026-11-28 07:51:06','2026-11-28 08:51:05.686442',4);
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
  KEY `idx_credit_note_original_invoice` (`tenant_id`,`company_id`,`credit_note_type`,`original_invoice_id`),
  KEY `idx_credit_note_company_date` (`tenant_id`,`company_id`,`credit_note_date`),
  KEY `idx_credit_note_company_status` (`tenant_id`,`company_id`,`status`),
  KEY `idx_credit_note_company_party` (`tenant_id`,`company_id`,`credit_note_type`,`party_id`),
  CONSTRAINT `chk_credit_note_amounts` CHECK (((`subtotal_amount` >= 0) and (`tax_amount` >= 0) and (`total_amount` >= 0) and (`total_amount` = (`subtotal_amount` + `tax_amount`)))),
  CONSTRAINT `chk_credit_note_type` CHECK ((`credit_note_type` in (_utf8mb4'SUPPLIER',_utf8mb4'CUSTOMER')))
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `credit_note`
--

LOCK TABLES `credit_note` WRITE;
/*!40000 ALTER TABLE `credit_note` DISABLE KEYS */;
INSERT INTO `credit_note` VALUES (1,3,3,'CUSTOMER','CCN-00001','2026-11-28',1,1,'REGISTERED','EUR','Test rettifica parziale gestiva_test_2.',NULL,216.00,47.52,263.52,'2026-11-28 07:02:56','2026-11-28 07:04:52');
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
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `credit_note_financial_position`
--

LOCK TABLES `credit_note_financial_position` WRITE;
/*!40000 ALTER TABLE `credit_note_financial_position` DISABLE KEYS */;
INSERT INTO `credit_note_financial_position` VALUES (1,3,3,1,'CUSTOMER','EUR',263.52,100.00,0.00,163.52,'PARTIALLY_SETTLED','2026-11-28 07:04:53','2026-11-28 07:06:06');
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
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `credit_note_line`
--

LOCK TABLES `credit_note_line` WRITE;
/*!40000 ALTER TABLE `credit_note_line` DISABLE KEYS */;
INSERT INTO `credit_note_line` VALUES (1,3,3,1,1,1,1,'Radiatore di prova per db gestiva_test_2',3.000,'PZ',9,'PZ','PZ',1.000000,80.00,10.00,22.00,216.00,47.52,263.52,'2026-11-28 07:02:56','2026-11-28 07:02:56');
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
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `customer`
--

LOCK TABLES `customer` WRITE;
/*!40000 ALTER TABLE `customer` DISABLE KEYS */;
INSERT INTO `customer` VALUES (1,3,'Rossi Srl','1239865778',NULL,'marco.albasini@pec.it','+13311675741','COMPANY','ACTIVE','2026-11-28 05:47:44','2026-11-28 05:47:44','Via della fontana 24','Montecastrilli','05026','Italia');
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
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `customer_credit_note_compensation`
--

LOCK TABLES `customer_credit_note_compensation` WRITE;
/*!40000 ALTER TABLE `customer_credit_note_compensation` DISABLE KEYS */;
INSERT INTO `customer_credit_note_compensation` VALUES (1,3,3,1,2,'7fc60cf8-04d9-4654-b43a-757a92e64983','2026-11-28',100.00,'Test compensazione cliente','2026-11-28 07:06:06','2026-11-28 07:06:06');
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
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `delivery_note`
--

LOCK TABLES `delivery_note` WRITE;
/*!40000 ALTER TABLE `delivery_note` DISABLE KEYS */;
INSERT INTO `delivery_note` VALUES (1,3,3,1,1,'DDT-00001','2026-11-28','ISSUED','Vendita','Franco',NULL,'EUR',360.00,79.20,439.20,NULL,'2026-11-28 05:55:11','2026-11-28 05:55:11',1,1);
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
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `delivery_note_line`
--

LOCK TABLES `delivery_note_line` WRITE;
/*!40000 ALTER TABLE `delivery_note_line` DISABLE KEYS */;
INSERT INTO `delivery_note_line` VALUES (1,3,3,1,1,1,'Radiatore di prova per db gestiva_test_2',5.000,'PZ',80.00,10.00,22.00,79.20,360.00,1,9,'PZ',1.000000);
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
) ENGINE=InnoDB AUTO_INCREMENT=37 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `document_sequence`
--

LOCK TABLES `document_sequence` WRITE;
/*!40000 ALTER TABLE `document_sequence` DISABLE KEYS */;
INSERT INTO `document_sequence` VALUES (17,3,3,'QUOTE','QUO-',2,5,'2026-11-28 06:53:41','2026-11-28 03:58:44'),(18,3,3,'SALES_ORDER','SO-',2,5,'2026-11-28 06:54:36','2026-11-28 03:58:44'),(19,3,3,'DELIVERY_NOTE','DDT-',2,5,'2026-11-28 06:55:11','2026-11-28 03:58:44'),(20,3,3,'SALES_INVOICE','INV-',2,5,'2026-11-28 06:55:39','2026-11-28 03:58:44'),(21,3,3,'PURCHASE_ORDER','PO-',2,5,'2026-11-28 05:34:07','2026-11-28 03:58:44'),(22,3,3,'GOODS_RECEIPT','GR-',2,5,'2026-11-28 05:42:43','2026-11-28 03:58:44'),(23,3,3,'SUPPLIER_INVOICE','SI-',2,5,'2026-11-28 05:57:39','2026-11-28 03:58:44'),(24,3,3,'JOURNAL_ENTRY','JE-',4,5,'2026-11-28 07:04:53','2026-11-28 03:58:44'),(25,3,3,'SUPPLIER_CREDIT_NOTE','SCN-',1,5,'2026-11-28 03:58:44','2026-11-28 03:58:44'),(26,3,3,'CUSTOMER_CREDIT_NOTE','CCN-',2,5,'2026-11-28 07:02:56','2026-11-28 03:58:44'),(27,3,4,'QUOTE','QUO-',1,5,'2026-11-28 07:51:06','2026-11-28 07:51:06'),(28,3,4,'SALES_ORDER','SO-',1,5,'2026-11-28 07:51:06','2026-11-28 07:51:06'),(29,3,4,'DELIVERY_NOTE','DDT-',1,5,'2026-11-28 07:51:06','2026-11-28 07:51:06'),(30,3,4,'SALES_INVOICE','INV-',1,5,'2026-11-28 07:51:06','2026-11-28 07:51:06'),(31,3,4,'PURCHASE_ORDER','PO-',1,5,'2026-11-28 07:51:06','2026-11-28 07:51:06'),(32,3,4,'GOODS_RECEIPT','GR-',1,5,'2026-11-28 07:51:06','2026-11-28 07:51:06'),(33,3,4,'SUPPLIER_INVOICE','SI-',1,5,'2026-11-28 07:51:06','2026-11-28 07:51:06'),(34,3,4,'JOURNAL_ENTRY','JE-',1,5,'2026-11-28 07:51:06','2026-11-28 07:51:06'),(35,3,4,'SUPPLIER_CREDIT_NOTE','SCN-',1,5,'2026-11-28 07:51:06','2026-11-28 07:51:06'),(36,3,4,'CUSTOMER_CREDIT_NOTE','CCN-',1,5,'2026-11-28 07:51:06','2026-11-28 07:51:06');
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
INSERT INTO `flyway_schema_history` VALUES (1,'1','init','SQL','V1__init.sql',1360899775,'root','2026-11-28 03:56:55',663,1),(2,'2','supplier invoice unique receipt','SQL','V2__supplier_invoice_unique_receipt.sql',1664283129,'root','2026-11-28 03:56:55',7,1),(3,'3','item purchase price','SQL','V3__item_purchase_price.sql',-1304951914,'root','2026-11-28 03:56:55',18,1),(4,'4','purchase order line uom','SQL','V4__purchase_order_line_uom.sql',626970204,'root','2026-11-28 03:56:55',9,1),(5,'5','goods receipt unique purchase order','SQL','V5__goods_receipt_unique_purchase_order.sql',-400995934,'root','2026-11-28 03:56:55',6,1),(6,'6','supplier invoice line uom snapshot','SQL','V6__supplier_invoice_line_uom_snapshot.sql',-1239444003,'root','2026-11-28 03:56:55',8,1),(7,'7','sales line uom snapshot','SQL','V7__sales_line_uom_snapshot.sql',-980629307,'root','2026-11-28 03:56:55',43,1),(8,'8','allow multiple goods receipts','SQL','V8__allow_multiple_goods_receipts.sql',1065059442,'root','2026-11-28 03:56:55',7,1),(9,'9','credit notes v2','SQL','V9__credit_notes_v2.sql',-1906745224,'root','2026-11-28 03:56:55',36,1),(10,'10','supplier credit note compensation','SQL','V10__supplier_credit_note_compensation.sql',-1664040414,'root','2026-11-28 03:56:55',33,1),(11,'11','customer credit note compensation','SQL','V11__customer_credit_note_compensation.sql',1160452534,'root','2026-11-28 03:56:55',8,1),(12,'12','inventory location transfer','SQL','V12__inventory_location_transfer.sql',-373215635,'root','2026-11-28 03:56:55',13,1),(13,'13','allow unlocated inventory transfer source','SQL','V13__allow_unlocated_inventory_transfer_source.sql',-1581458141,'root','2026-11-28 03:56:55',16,1),(14,'14','inventory lot tracking','SQL','V14__inventory_lot_tracking.sql',1010624432,'root','2026-11-28 03:56:55',68,1);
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
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `goods_receipt`
--

LOCK TABLES `goods_receipt` WRITE;
/*!40000 ALTER TABLE `goods_receipt` DISABLE KEYS */;
INSERT INTO `goods_receipt` VALUES (1,3,3,'GR-00001','2026-11-28',1,1,'Ricezione automatica da ordine fornitore PO-00001','2026-11-28 05:42:43','2026-11-28 05:42:43',1,1);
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
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `goods_receipt_line`
--

LOCK TABLES `goods_receipt_line` WRITE;
/*!40000 ALTER TABLE `goods_receipt_line` DISABLE KEYS */;
INSERT INTO `goods_receipt_line` VALUES (1,3,1,1,1,1,'Radiatore di prova per db gestiva_test_2',50.000,'2026-11-28 05:42:43','2026-11-28 05:42:43',72.0000,3600.0000);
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
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_gr_line_lot` (`goods_receipt_line_id`,`lot_id`),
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
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `inventory_layer`
--

LOCK TABLES `inventory_layer` WRITE;
/*!40000 ALTER TABLE `inventory_layer` DISABLE KEYS */;
INSERT INTO `inventory_layer` VALUES (1,3,3,1,1,1,NULL,1,'2026-11-28',50.000,45.000,72.0000,_binary '\0','2026-11-28 05:42:43','2026-11-28 06:55:11');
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
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `inventory_layer_consumption`
--

LOCK TABLES `inventory_layer_consumption` WRITE;
/*!40000 ALTER TABLE `inventory_layer_consumption` DISABLE KEYS */;
INSERT INTO `inventory_layer_consumption` VALUES (1,3,3,1,2,1,5.000,72.0000,360.0000,'2026-11-28 06:55:11','2026-11-28 06:55:11');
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
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_location_transfer_operation` (`tenant_id`,`company_id`,`operation_key`),
  UNIQUE KEY `uk_location_transfer_out_movement` (`out_movement_id`),
  UNIQUE KEY `uk_location_transfer_in_movement` (`in_movement_id`),
  KEY `idx_location_transfer_context` (`tenant_id`,`company_id`,`warehouse_id`,`item_id`),
  KEY `idx_location_transfer_date` (`tenant_id`,`company_id`,`movement_date`),
  KEY `idx_inv_transfer_lot_context` (`tenant_id`,`item_id`,`lot_id`,`company_id`,`warehouse_id`,`movement_date`,`id`),
  CONSTRAINT `fk_inv_transfer_lot_context` FOREIGN KEY (`tenant_id`, `item_id`, `lot_id`) REFERENCES `inventory_lot` (`tenant_id`, `item_id`, `id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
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
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_inventory_lot_item_code` (`tenant_id`,`item_id`,`lot_code`),
  UNIQUE KEY `uk_inventory_lot_context` (`tenant_id`,`item_id`,`id`),
  KEY `fk_inventory_lot_item` (`item_id`),
  KEY `idx_inventory_lot_item` (`tenant_id`,`item_id`),
  KEY `idx_inventory_lot_expiration` (`tenant_id`,`expiration_date`),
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
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `inventory_movement`
--

LOCK TABLES `inventory_movement` WRITE;
/*!40000 ALTER TABLE `inventory_movement` DISABLE KEYS */;
INSERT INTO `inventory_movement` VALUES (1,3,3,1,NULL,'2026-11-28','IN','PURCHASE_RECEIPT',50.000,72.0000,3600.0000,'GOODS_RECEIPT',1,'Carico da ricevimento merci GR-00001',_binary '\0',NULL,'2026-11-28 05:42:43','2026-11-28 05:42:43',1,1),(2,3,3,1,NULL,'2026-11-28','OUT','SALES_DELIVERY',5.000,72.0000,360.0000,'DELIVERY_NOTE',1,'Scarico da DDT DDT-00001',_binary '\0',NULL,'2026-11-28 06:55:11','2026-11-28 06:55:11',1,1);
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
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_inventory_serial_item_number` (`tenant_id`,`item_id`,`serial_number`),
  KEY `fk_inventory_serial_item` (`item_id`),
  KEY `idx_inventory_serial_item` (`tenant_id`,`item_id`),
  KEY `idx_inventory_serial_expiration` (`tenant_id`,`expiration_date`),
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
  `sales_order_id` bigint NOT NULL,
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
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_invoice_tenant_company_number` (`tenant_id`,`company_id`,`invoice_number`),
  UNIQUE KEY `uk_invoice_tenant_company_sales_order` (`tenant_id`,`company_id`,`sales_order_id`),
  UNIQUE KEY `uk_invoice_tenant_company_delivery_note` (`tenant_id`,`company_id`,`delivery_note_id`),
  KEY `idx_invoice_tenant` (`tenant_id`),
  KEY `idx_invoice_delivery_note` (`tenant_id`,`delivery_note_id`),
  KEY `idx_invoice_sales_order` (`tenant_id`,`sales_order_id`),
  KEY `idx_invoice_customer` (`tenant_id`,`customer_id`),
  KEY `idx_invoice_date` (`tenant_id`,`invoice_date`),
  KEY `idx_invoice_company_date` (`tenant_id`,`company_id`,`invoice_date`),
  KEY `idx_invoice_company_customer` (`tenant_id`,`company_id`,`customer_id`),
  KEY `idx_invoice_company_sales_order` (`tenant_id`,`company_id`,`sales_order_id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `invoice`
--

LOCK TABLES `invoice` WRITE;
/*!40000 ALTER TABLE `invoice` DISABLE KEYS */;
INSERT INTO `invoice` VALUES (1,3,3,1,1,1,'INV-00001','2026-11-28','ISSUED','EUR',360.00,79.20,439.20,NULL,'2026-11-28 05:55:39','2026-11-28 05:55:39');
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
  KEY `idx_invoice_line_invoice` (`tenant_id`,`invoice_id`),
  KEY `idx_invoice_line_item` (`tenant_id`,`item_id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `invoice_line`
--

LOCK TABLES `invoice_line` WRITE;
/*!40000 ALTER TABLE `invoice_line` DISABLE KEYS */;
INSERT INTO `invoice_line` VALUES (1,3,1,1,1,1,'Radiatore di prova per db gestiva_test_2',5.000,'PZ',80.00,10.00,22.00,79.20,360.00,1,9,'PZ',1.000000);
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
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `item`
--

LOCK TABLES `item` WRITE;
/*!40000 ALTER TABLE `item` DISABLE KEYS */;
INSERT INTO `item` VALUES (1,3,'ART-001',NULL,'Radiatore di prova Gestiva V2','Radiatore di prova per db gestiva_test_2','PRODUCT',9,'NONE',0,1,85.00,80.00,22.00,'2026-11-28 04:22:13','2026-11-28 04:22:13');
/*!40000 ALTER TABLE `item` ENABLE KEYS */;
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
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `item_uom`
--

LOCK TABLES `item_uom` WRITE;
/*!40000 ALTER TABLE `item_uom` DISABLE KEYS */;
INSERT INTO `item_uom` VALUES (1,3,1,17,10.000000,1,1,NULL,1,'2026-11-28 05:26:09','2026-11-28 05:26:09');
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
  UNIQUE KEY `uk_journal_entry_supplier_invoice` (`tenant_id`,`company_id`,`supplier_invoice_unique_ref`),
  UNIQUE KEY `uk_journal_entry_supplier_credit_note` (`tenant_id`,`company_id`,`supplier_credit_note_unique_ref`),
  UNIQUE KEY `uk_journal_entry_customer_credit_note` (`tenant_id`,`company_id`,`customer_credit_note_unique_ref`),
  KEY `idx_journal_entry_tenant_date` (`tenant_id`,`entry_date`),
  KEY `idx_journal_entry_tenant_causal` (`tenant_id`,`causal_code`),
  KEY `idx_journal_entry_tenant_ref` (`tenant_id`,`reference_type`,`reference_id`),
  KEY `idx_journal_entry_company_date` (`tenant_id`,`company_id`,`entry_date`),
  KEY `idx_journal_entry_company_causal` (`tenant_id`,`company_id`,`causal_code`),
  KEY `idx_journal_entry_company_ref` (`tenant_id`,`company_id`,`reference_type`,`reference_id`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `journal_entry`
--

LOCK TABLES `journal_entry` WRITE;
/*!40000 ALTER TABLE `journal_entry` DISABLE KEYS */;
INSERT INTO `journal_entry` (`id`, `tenant_id`, `company_id`, `entry_number`, `entry_date`, `causal_code`, `description`, `reference_type`, `reference_id`, `currency_code`, `total_debit`, `total_credit`, `posted`, `notes`, `created_at`, `updated_at`) VALUES (1,3,3,'JE-00001','2026-11-28','PURCHASE_INVOICE','Fattura fornitore SI-00001','SUPPLIER_INVOICE',1,'EUR',4392.00,4392.00,_binary '','Fattura fornitore generata da ricezione merci GR-00001','2026-11-28 05:58:11','2026-11-28 05:58:11'),(2,3,3,'JE-00002','2026-11-28','SALES_INVOICE','Fattura cliente INV-00001','CUSTOMER_INVOICE',1,'EUR',439.20,439.20,_binary '',NULL,'2026-11-28 06:55:39','2026-11-28 06:55:39'),(3,3,3,'JE-00003','2026-11-28','CUSTOMER_CREDIT_NOTE','Nota di credito cliente CCN-00001','CUSTOMER_CREDIT_NOTE',1,'EUR',263.52,263.52,_binary '','Test rettifica parziale gestiva_test_2.','2026-11-28 07:04:52','2026-11-28 07:04:52');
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
  KEY `idx_journal_entry_line_tenant_entry` (`tenant_id`,`journal_entry_id`),
  KEY `idx_journal_entry_line_tenant_account` (`tenant_id`,`account_id`),
  KEY `idx_journal_line_company_entry` (`tenant_id`,`company_id`,`journal_entry_id`),
  KEY `idx_journal_line_company_account` (`tenant_id`,`company_id`,`account_id`)
) ENGINE=InnoDB AUTO_INCREMENT=10 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `journal_entry_line`
--

LOCK TABLES `journal_entry_line` WRITE;
/*!40000 ALTER TABLE `journal_entry_line` DISABLE KEYS */;
INSERT INTO `journal_entry_line` VALUES (1,3,3,1,1,226,'Rilevazione costo acquisto',3600.00,0.00,'2026-11-28 05:58:11','2026-11-28 05:58:11'),(2,3,3,1,2,221,'IVA a credito',792.00,0.00,'2026-11-28 05:58:11','2026-11-28 05:58:11'),(3,3,3,1,3,218,'Rilevazione debito fornitore',0.00,4392.00,'2026-11-28 05:58:11','2026-11-28 05:58:11'),(4,3,3,2,1,215,'Rilevazione credito cliente',439.20,0.00,'2026-11-28 06:55:39','2026-11-28 06:55:39'),(5,3,3,2,2,224,'Ricavi da vendite',0.00,360.00,'2026-11-28 06:55:39','2026-11-28 06:55:39'),(6,3,3,2,3,220,'IVA a debito',0.00,79.20,'2026-11-28 06:55:39','2026-11-28 06:55:39'),(7,3,3,3,1,224,'Rettifica ricavi da vendite',216.00,0.00,'2026-11-28 07:04:52','2026-11-28 07:04:52'),(8,3,3,3,2,220,'Rettifica IVA a debito',47.52,0.00,'2026-11-28 07:04:52','2026-11-28 07:04:52'),(9,3,3,3,3,215,'Riduzione crediti verso clienti',0.00,263.52,'2026-11-28 07:04:52','2026-11-28 07:04:52');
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
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `payment_due`
--

LOCK TABLES `payment_due` WRITE;
/*!40000 ALTER TABLE `payment_due` DISABLE KEYS */;
INSERT INTO `payment_due` VALUES (1,3,3,'PAYABLE','SUPPLIER',1,'SI-00001','2026-11-28','2026-12-28','SUPPLIER_INVOICE',1,'EUR',4392.00,0.00,0.00,4392.00,'OPEN','Scadenza generata da fattura fornitore','2026-11-28 05:58:11','2026-11-28 05:58:11'),(2,3,3,'RECEIVABLE','CUSTOMER',1,'INV-00001','2026-11-28','2026-12-28','CUSTOMER_INVOICE',1,'EUR',439.20,0.00,100.00,339.20,'PARTIALLY_PAID','Scadenza generata da fattura cliente','2026-11-28 06:55:39','2026-11-28 07:06:06');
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
INSERT INTO `persistent_logins` VALUES ('azienda-demo|malbasini@gmail.com','OwiuXAFLVGBje2GTEvtEMA==','gwNOwM/RarwiSpalHl2Iqw==','2026-12-01 06:16:38'),('azienda-demo|malbasini@gmail.com','YWjA4Qb5xiXNFv6NMLrBmg==','8DT2tf94L0Ys77mxBYdupA==','2026-11-29 11:24:00');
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
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `purchase_order`
--

LOCK TABLES `purchase_order` WRITE;
/*!40000 ALTER TABLE `purchase_order` DISABLE KEYS */;
INSERT INTO `purchase_order` VALUES (1,3,3,'PO-00001','2026-11-28','2026-12-05',1,'CONFIRMED','EUR','',3600.00,792.00,4392.00,'2026-11-28 05:34:07','2026-11-28 05:34:54');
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
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `purchase_order_line`
--

LOCK TABLES `purchase_order_line` WRITE;
/*!40000 ALTER TABLE `purchase_order_line` DISABLE KEYS */;
INSERT INTO `purchase_order_line` VALUES (1,3,1,1,1,17,10.000000,'Radiatore di prova per db gestiva_test_2',5.000,800.00,10.00,22.00,3600.00,792.00,4392.00,'2026-11-28 05:34:07','2026-11-28 05:34:07');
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
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `quote`
--

LOCK TABLES `quote` WRITE;
/*!40000 ALTER TABLE `quote` DISABLE KEYS */;
INSERT INTO `quote` VALUES (1,3,1,'QUO-00001','2026-11-28','2026-12-28','ACCEPTED','EUR',360.00,79.20,439.20,'Preventivo per Rossi Srl','2026-11-28 07:53:41','2026-11-28 07:53:41',3);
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
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `quote_line`
--

LOCK TABLES `quote_line` WRITE;
/*!40000 ALTER TABLE `quote_line` DISABLE KEYS */;
INSERT INTO `quote_line` VALUES (2,3,3,1,1,'Radiatore di prova per db gestiva_test_2',5.000,'PZ',80.00,10.00,22.00,360.00,'2026-11-28 07:53:41','2026-11-28 07:53:41',NULL,NULL,NULL,1,9,'PZ',1.000000);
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
) ENGINE=InnoDB AUTO_INCREMENT=26 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `role`
--

LOCK TABLES `role` WRITE;
/*!40000 ALTER TABLE `role` DISABLE KEYS */;
INSERT INTO `role` VALUES (21,'2026-11-28 04:58:44.536236','2026-11-28 04:58:44.536240',3,'ROLE_ADMIN','Amministratore',_binary ''),(22,'2026-11-28 04:58:44.536967','2026-11-28 04:58:44.536971',3,'ROLE_ACCOUNTING','Contabilità',_binary ''),(23,'2026-11-28 04:58:44.537546','2026-11-28 04:58:44.537550',3,'ROLE_SALES','Vendite',_binary ''),(24,'2026-11-28 04:58:44.538090','2026-11-28 04:58:44.538094',3,'ROLE_PURCHASING','Acquisti',_binary ''),(25,'2026-11-28 04:58:44.538639','2026-11-28 04:58:44.538642',3,'ROLE_WAREHOUSE','Magazzino',_binary '');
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
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sales_order`
--

LOCK TABLES `sales_order` WRITE;
/*!40000 ALTER TABLE `sales_order` DISABLE KEYS */;
INSERT INTO `sales_order` VALUES (1,3,3,1,1,'SO-00001','2026-11-28','FULFILLED','EUR',439.20,'2026-11-28 07:54:36','2026-11-28 07:54:45',360.00,79.20);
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
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sales_order_line`
--

LOCK TABLES `sales_order_line` WRITE;
/*!40000 ALTER TABLE `sales_order_line` DISABLE KEYS */;
INSERT INTO `sales_order_line` VALUES (1,3,3,1,1,'Radiatore di prova per db gestiva_test_2',5.000,'PZ',80.00,360.00,'2026-11-28 07:54:36','2026-11-28 07:54:36',10.00,22.00,79.20,1,9,'PZ',1.000000);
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
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `supplier`
--

LOCK TABLES `supplier` WRITE;
/*!40000 ALTER TABLE `supplier` DISABLE KEYS */;
INSERT INTO `supplier` VALUES (1,3,'SUP-001','Fornitore Demo Srl','IT0984327898','LBSMRC69A04F457F','fornitore@example.com','+393476681161','VIA GIAN DOMENICO ROMAGNOSI 11','TERNI','05100','TR','IT','Fornitore Demo per db gestiva_test_2',1,'2026-11-28 04:46:09','2026-11-28 04:46:25');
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
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `supplier_invoice`
--

LOCK TABLES `supplier_invoice` WRITE;
/*!40000 ALTER TABLE `supplier_invoice` DISABLE KEYS */;
INSERT INTO `supplier_invoice` VALUES (1,3,3,'SI-00001','2026-11-28',1,1,1,'REGISTERED','EUR','Fattura fornitore generata da ricezione merci GR-00001',3600.00,792.00,4392.00,'2026-11-28 05:57:39','2026-11-28 05:58:11');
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
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `supplier_invoice_line`
--

LOCK TABLES `supplier_invoice_line` WRITE;
/*!40000 ALTER TABLE `supplier_invoice_line` DISABLE KEYS */;
INSERT INTO `supplier_invoice_line` VALUES (1,3,1,1,1,'Radiatore di prova per db gestiva_test_2',5.000,800.00,10.00,22.00,3600.00,792.00,4392.00,'2026-11-28 05:57:39','2026-11-28 05:57:39',17,'BOX','PZ',10.000000);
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
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `tenant`
--

LOCK TABLES `tenant` WRITE;
/*!40000 ALTER TABLE `tenant` DISABLE KEYS */;
INSERT INTO `tenant` VALUES (3,'Azienda Demo','azienda-demo','marco.albasini@pec.it','ACTIVE','it','EUR','2026-11-28 04:58:44','2026-11-28 04:58:44','FIFO',1,'ACTIVE','PROFESSIONAL');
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
) ENGINE=InnoDB AUTO_INCREMENT=18 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `unit_of_measure`
--

LOCK TABLES `unit_of_measure` WRITE;
/*!40000 ALTER TABLE `unit_of_measure` DISABLE KEYS */;
INSERT INTO `unit_of_measure` VALUES (9,3,'PZ','Pezzo','pz','UNIT',0,1,'2026-11-28 04:58:44','2026-11-28 04:58:44'),(10,3,'KG','Chilogrammo','kg','MASS',3,1,'2026-11-28 04:58:44','2026-11-28 04:58:44'),(11,3,'G','Grammo','g','MASS',3,1,'2026-11-28 04:58:44','2026-11-28 04:58:44'),(12,3,'L','Litro','l','VOLUME',3,1,'2026-11-28 04:58:44','2026-11-28 04:58:44'),(13,3,'ML','Millilitro','ml','VOLUME',3,1,'2026-11-28 04:58:44','2026-11-28 04:58:44'),(14,3,'M','Metro','m','LENGTH',3,1,'2026-11-28 04:58:44','2026-11-28 04:58:44'),(15,3,'M2','Metro quadrato','m²','AREA',3,1,'2026-11-28 04:58:44','2026-11-28 04:58:44'),(16,3,'H','Ora','h','TIME',2,1,'2026-11-28 04:58:44','2026-11-28 04:58:44'),(17,3,'BOX','Scatola','box','UNIT',0,1,'2026-11-28 05:25:00','2026-11-28 05:25:00');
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
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `user_company_access`
--

LOCK TABLES `user_company_access` WRITE;
/*!40000 ALTER TABLE `user_company_access` DISABLE KEYS */;
INSERT INTO `user_company_access` VALUES (1,3,3,3,'2026-11-28 06:02:12','2026-11-28 06:02:12');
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
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `user_role`
--

LOCK TABLES `user_role` WRITE;
/*!40000 ALTER TABLE `user_role` DISABLE KEYS */;
INSERT INTO `user_role` VALUES (2,'2026-11-28 04:58:44.544453','2026-11-28 04:58:44.544457',3,21,2),(3,'2026-11-28 06:02:11.564408','2026-11-28 06:02:11.564428',3,25,3);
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
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `warehouse`
--

LOCK TABLES `warehouse` WRITE;
/*!40000 ALTER TABLE `warehouse` DISABLE KEYS */;
INSERT INTO `warehouse` VALUES (1,3,3,'MAG-01','MAGAZZINO 1','Magazzino di test Gestiva V2','PHYSICAL',0,1,NULL,NULL);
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
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `warehouse_location`
--

LOCK TABLES `warehouse_location` WRITE;
/*!40000 ALTER TABLE `warehouse_location` DISABLE KEYS */;
INSERT INTO `warehouse_location` VALUES (1,3,1,NULL,'A-01','Area A - Collaudo ubicazioni U1','STORAGE',NULL,1,'2026-11-28 05:41:26','2026-11-28 05:41:26'),(2,3,1,1,'A-01-001','Scaffale 01 - Area A','STORAGE',NULL,1,'2026-11-28 05:42:35','2026-11-28 05:42:35'),(3,3,1,NULL,'B-01','Area B','STORAGE',NULL,1,'2026-11-28 05:43:20','2026-11-28 05:43:20'),(4,3,1,3,'B-01-001','Scaffale 01 - Area B','STORAGE',NULL,1,'2026-11-28 05:44:18','2026-11-28 05:44:18');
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

-- Dump completed on 2026-12-01 20:18:39
