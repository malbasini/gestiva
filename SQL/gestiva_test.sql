-- MySQL dump 10.13  Distrib 8.0.45, for macos15 (arm64)
--
-- Host: localhost    Database: gestiva_test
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
) ENGINE=InnoDB AUTO_INCREMENT=229 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `account`
--

LOCK TABLES `account` WRITE;
/*!40000 ALTER TABLE `account` DISABLE KEYS */;
INSERT INTO `account` VALUES (1,0,NULL,'1000','Attività','ASSET','DEBIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-05-09 19:00:20','2026-05-09 19:00:20'),(2,0,NULL,'1100','Disponibilità liquide','ASSET','DEBIT',1,2,_binary '\0',_binary '',_binary '',NULL,'2026-05-09 19:00:20','2026-05-09 19:00:20'),(3,0,NULL,'1110','Cassa','ASSET','DEBIT',2,3,_binary '',_binary '',_binary '',NULL,'2026-05-09 19:00:20','2026-05-09 19:00:20'),(4,0,NULL,'1120','Banca','ASSET','DEBIT',2,3,_binary '',_binary '',_binary '',NULL,'2026-05-09 19:00:20','2026-05-09 19:00:20'),(5,0,NULL,'1200','Crediti commerciali','ASSET','DEBIT',1,2,_binary '\0',_binary '',_binary '',NULL,'2026-05-09 19:00:20','2026-05-09 19:00:20'),(6,0,NULL,'1210','Crediti verso clienti','ASSET','DEBIT',5,3,_binary '',_binary '',_binary '',NULL,'2026-05-09 19:00:20','2026-05-09 19:00:20'),(7,0,NULL,'2000','Passività','LIABILITY','CREDIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-05-09 19:00:20','2026-05-09 19:00:20'),(8,0,NULL,'2100','Debiti commerciali','LIABILITY','CREDIT',7,2,_binary '\0',_binary '',_binary '',NULL,'2026-05-09 19:00:20','2026-05-09 19:00:20'),(9,0,NULL,'2110','Debiti verso fornitori','LIABILITY','CREDIT',8,3,_binary '',_binary '',_binary '',NULL,'2026-05-09 19:00:20','2026-05-09 19:00:20'),(10,0,NULL,'2200','Debiti tributari','LIABILITY','CREDIT',7,2,_binary '\0',_binary '',_binary '',NULL,'2026-05-09 19:00:20','2026-05-09 19:00:20'),(11,0,NULL,'2210','IVA a debito','LIABILITY','CREDIT',10,3,_binary '',_binary '',_binary '',NULL,'2026-05-09 19:00:20','2026-05-09 19:00:20'),(12,0,NULL,'2220','IVA a credito','ASSET','DEBIT',1,2,_binary '',_binary '',_binary '',NULL,'2026-05-09 19:00:20','2026-05-09 19:00:20'),(13,0,NULL,'3000','Patrimonio netto','EQUITY','CREDIT',NULL,1,_binary '',_binary '',_binary '',NULL,'2026-05-09 19:00:20','2026-05-09 19:00:20'),(14,0,NULL,'4000','Ricavi','REVENUE','CREDIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-05-09 19:00:20','2026-05-09 19:00:20'),(15,0,NULL,'4100','Ricavi da vendite','REVENUE','CREDIT',14,2,_binary '',_binary '',_binary '',NULL,'2026-05-09 19:00:20','2026-05-09 19:00:20'),(16,0,NULL,'5000','Costi','COST','DEBIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-05-09 19:00:20','2026-05-09 19:00:20'),(17,0,NULL,'5100','Acquisti merci','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-05-09 19:00:20','2026-05-09 19:00:20'),(18,0,NULL,'5200','Costi per servizi','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-05-09 19:00:20','2026-05-09 19:00:20'),(19,0,NULL,'5300','Spese bancarie','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-05-09 19:00:20','2026-05-09 19:00:20'),(20,91,NULL,'1000','Attività','ASSET','DEBIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-05-14 15:54:51','2026-05-14 15:54:51'),(21,91,NULL,'1100','Disponibilità liquide','ASSET','DEBIT',1,2,_binary '\0',_binary '',_binary '',NULL,'2026-05-14 15:55:03','2026-05-14 15:55:03'),(22,91,NULL,'1110','Cassa','ASSET','DEBIT',2,3,_binary '',_binary '',_binary '',NULL,'2026-05-14 15:55:15','2026-05-14 15:55:15'),(23,91,NULL,'1120','Banca','ASSET','DEBIT',2,3,_binary '',_binary '',_binary '',NULL,'2026-05-14 15:55:15','2026-05-14 15:55:15'),(24,91,NULL,'1200','Crediti commerciali','ASSET','DEBIT',1,2,_binary '\0',_binary '',_binary '',NULL,'2026-05-14 15:55:15','2026-05-14 15:55:15'),(25,91,NULL,'1210','Crediti verso clienti','ASSET','DEBIT',5,3,_binary '',_binary '',_binary '',NULL,'2026-05-14 15:55:15','2026-05-14 15:55:15'),(26,91,NULL,'2000','Passività','LIABILITY','CREDIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-05-14 15:55:15','2026-05-14 15:55:15'),(27,91,NULL,'2100','Debiti commerciali','LIABILITY','CREDIT',7,2,_binary '\0',_binary '',_binary '',NULL,'2026-05-14 15:55:15','2026-05-14 15:55:15'),(28,91,NULL,'2110','Debiti verso fornitori','LIABILITY','CREDIT',8,3,_binary '',_binary '',_binary '',NULL,'2026-05-14 15:55:15','2026-05-14 15:55:15'),(29,91,NULL,'2200','Debiti tributari','LIABILITY','CREDIT',7,2,_binary '\0',_binary '',_binary '',NULL,'2026-05-14 15:55:15','2026-05-14 15:55:15'),(30,91,NULL,'2210','IVA a debito','LIABILITY','CREDIT',10,3,_binary '',_binary '',_binary '',NULL,'2026-05-14 15:55:15','2026-05-14 15:55:15'),(31,91,NULL,'2220','IVA a credito','ASSET','DEBIT',1,2,_binary '',_binary '',_binary '',NULL,'2026-05-14 15:55:15','2026-05-14 15:55:15'),(32,91,NULL,'3000','Patrimonio netto','EQUITY','CREDIT',NULL,1,_binary '',_binary '',_binary '',NULL,'2026-05-14 15:55:15','2026-05-14 15:55:15'),(33,91,NULL,'4000','Ricavi','REVENUE','CREDIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-05-14 15:55:15','2026-05-14 15:55:15'),(34,91,NULL,'4100','Ricavi da vendite','REVENUE','CREDIT',14,2,_binary '',_binary '',_binary '',NULL,'2026-05-14 15:55:15','2026-05-14 15:55:15'),(35,91,NULL,'5000','Costi','COST','DEBIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-05-14 15:55:15','2026-05-14 15:55:15'),(36,91,NULL,'5100','Acquisti merci','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-05-14 15:55:15','2026-05-14 15:55:15'),(37,91,NULL,'5200','Costi per servizi','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-05-14 15:55:15','2026-05-14 15:55:15'),(38,91,NULL,'5300','Spese bancarie','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-05-14 15:55:15','2026-05-14 15:55:15'),(39,92,NULL,'1000','Attività','ASSET','DEBIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-05-16 19:45:51','2026-05-16 19:45:51'),(40,92,NULL,'1100','Disponibilità liquide','ASSET','DEBIT',1,2,_binary '\0',_binary '',_binary '',NULL,'2026-05-16 19:45:51','2026-05-16 19:45:51'),(41,92,NULL,'1110','Cassa','ASSET','DEBIT',2,3,_binary '',_binary '',_binary '',NULL,'2026-05-16 19:45:51','2026-05-16 19:45:51'),(42,92,NULL,'1120','Banca','ASSET','DEBIT',2,3,_binary '',_binary '',_binary '',NULL,'2026-05-16 19:45:51','2026-05-16 19:45:51'),(43,92,NULL,'1200','Crediti commerciali','ASSET','DEBIT',1,2,_binary '\0',_binary '',_binary '',NULL,'2026-05-16 19:45:51','2026-05-16 19:45:51'),(44,92,NULL,'1210','Crediti verso clienti','ASSET','DEBIT',5,3,_binary '',_binary '',_binary '',NULL,'2026-05-16 19:45:51','2026-05-16 19:45:51'),(45,92,NULL,'2000','Passività','LIABILITY','CREDIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-05-16 19:45:51','2026-05-16 19:45:51'),(46,92,NULL,'2100','Debiti commerciali','LIABILITY','CREDIT',7,2,_binary '\0',_binary '',_binary '',NULL,'2026-05-16 19:45:51','2026-05-16 19:45:51'),(47,92,NULL,'2110','Debiti verso fornitori','LIABILITY','CREDIT',8,3,_binary '',_binary '',_binary '',NULL,'2026-05-16 19:45:51','2026-05-16 19:45:51'),(48,92,NULL,'2200','Debiti tributari','LIABILITY','CREDIT',7,2,_binary '\0',_binary '',_binary '',NULL,'2026-05-16 19:45:51','2026-05-16 19:45:51'),(49,92,NULL,'2210','IVA a debito','LIABILITY','CREDIT',10,3,_binary '',_binary '',_binary '',NULL,'2026-05-16 19:45:51','2026-05-16 19:45:51'),(50,92,NULL,'2220','IVA a credito','ASSET','DEBIT',1,2,_binary '',_binary '',_binary '',NULL,'2026-05-16 19:45:51','2026-05-16 19:45:51'),(51,92,NULL,'3000','Patrimonio netto','EQUITY','CREDIT',NULL,1,_binary '',_binary '',_binary '',NULL,'2026-05-16 19:45:51','2026-05-16 19:45:51'),(52,92,NULL,'4000','Ricavi','REVENUE','CREDIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-05-16 19:45:51','2026-05-16 19:45:51'),(53,92,NULL,'4100','Ricavi da vendite','REVENUE','CREDIT',14,2,_binary '',_binary '',_binary '',NULL,'2026-05-16 19:45:51','2026-05-16 19:45:51'),(54,92,NULL,'5000','Costi','COST','DEBIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-05-16 19:45:51','2026-05-16 19:45:51'),(55,92,NULL,'5100','Acquisti merci','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-05-16 19:45:51','2026-05-16 19:45:51'),(56,92,NULL,'5200','Costi per servizi','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-05-16 19:45:51','2026-05-16 19:45:51'),(57,92,NULL,'5300','Spese bancarie','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-05-16 19:45:51','2026-05-16 19:45:51'),(58,93,NULL,'1000','Attività','ASSET','DEBIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-05-20 07:49:39','2026-05-20 07:49:39'),(59,93,NULL,'1100','Disponibilità liquide','ASSET','DEBIT',1,2,_binary '\0',_binary '',_binary '',NULL,'2026-05-20 07:49:39','2026-05-20 07:49:39'),(60,93,NULL,'1110','Cassa','ASSET','DEBIT',2,3,_binary '',_binary '',_binary '',NULL,'2026-05-20 07:49:39','2026-05-20 07:49:39'),(61,93,NULL,'1120','Banca','ASSET','DEBIT',2,3,_binary '',_binary '',_binary '',NULL,'2026-05-20 07:49:39','2026-05-20 07:49:39'),(62,93,NULL,'1200','Crediti commerciali','ASSET','DEBIT',1,2,_binary '\0',_binary '',_binary '',NULL,'2026-05-20 07:49:39','2026-05-20 07:49:39'),(63,93,NULL,'1210','Crediti verso clienti','ASSET','DEBIT',5,3,_binary '',_binary '',_binary '',NULL,'2026-05-20 07:49:39','2026-05-20 07:49:39'),(64,93,NULL,'2000','Passività','LIABILITY','CREDIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-05-20 07:49:39','2026-05-20 07:49:39'),(65,93,NULL,'2100','Debiti commerciali','LIABILITY','CREDIT',7,2,_binary '\0',_binary '',_binary '',NULL,'2026-05-20 07:49:39','2026-05-20 07:49:39'),(66,93,NULL,'2110','Debiti verso fornitori','LIABILITY','CREDIT',8,3,_binary '',_binary '',_binary '',NULL,'2026-05-20 07:49:39','2026-05-20 07:49:39'),(67,93,NULL,'2200','Debiti tributari','LIABILITY','CREDIT',7,2,_binary '\0',_binary '',_binary '',NULL,'2026-05-20 07:49:39','2026-05-20 07:49:39'),(68,93,NULL,'2210','IVA a debito','LIABILITY','CREDIT',10,3,_binary '',_binary '',_binary '',NULL,'2026-05-20 07:49:39','2026-05-20 07:49:39'),(69,93,NULL,'2220','IVA a credito','ASSET','DEBIT',1,2,_binary '',_binary '',_binary '',NULL,'2026-05-20 07:49:39','2026-05-20 07:49:39'),(70,93,NULL,'3000','Patrimonio netto','EQUITY','CREDIT',NULL,1,_binary '',_binary '',_binary '',NULL,'2026-05-20 07:49:39','2026-05-20 07:49:39'),(71,93,NULL,'4000','Ricavi','REVENUE','CREDIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-05-20 07:49:39','2026-05-20 07:49:39'),(72,93,NULL,'4100','Ricavi da vendite','REVENUE','CREDIT',14,2,_binary '',_binary '',_binary '',NULL,'2026-05-20 07:49:39','2026-05-20 07:49:39'),(73,93,NULL,'5000','Costi','COST','DEBIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-05-20 07:49:39','2026-05-20 07:49:39'),(74,93,NULL,'5100','Acquisti merci','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-05-20 07:49:39','2026-05-20 07:49:39'),(75,93,NULL,'5200','Costi per servizi','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-05-20 07:49:39','2026-05-20 07:49:39'),(76,93,NULL,'5300','Spese bancarie','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-05-20 07:49:39','2026-05-20 07:49:39'),(77,94,NULL,'1000','Attività','ASSET','DEBIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-06-02 14:31:36','2026-06-02 14:31:36'),(78,94,NULL,'1100','Disponibilità liquide','ASSET','DEBIT',1,2,_binary '\0',_binary '',_binary '',NULL,'2026-06-02 14:31:36','2026-06-02 14:31:36'),(79,94,NULL,'1110','Cassa','ASSET','DEBIT',2,3,_binary '',_binary '',_binary '',NULL,'2026-06-02 14:31:36','2026-06-02 14:31:36'),(80,94,NULL,'1120','Banca','ASSET','DEBIT',2,3,_binary '',_binary '',_binary '',NULL,'2026-06-02 14:31:36','2026-06-02 14:31:36'),(81,94,NULL,'1200','Crediti commerciali','ASSET','DEBIT',1,2,_binary '\0',_binary '',_binary '',NULL,'2026-06-02 14:31:36','2026-06-02 14:31:36'),(82,94,NULL,'1210','Crediti verso clienti','ASSET','DEBIT',5,3,_binary '',_binary '',_binary '',NULL,'2026-06-02 14:31:36','2026-06-02 14:31:36'),(83,94,NULL,'2000','Passività','LIABILITY','CREDIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-06-02 14:31:36','2026-06-02 14:31:36'),(84,94,NULL,'2100','Debiti commerciali','LIABILITY','CREDIT',7,2,_binary '\0',_binary '',_binary '',NULL,'2026-06-02 14:31:36','2026-06-02 14:31:36'),(85,94,NULL,'2110','Debiti verso fornitori','LIABILITY','CREDIT',8,3,_binary '',_binary '',_binary '',NULL,'2026-06-02 14:31:36','2026-06-02 14:31:36'),(86,94,NULL,'2200','Debiti tributari','LIABILITY','CREDIT',7,2,_binary '\0',_binary '',_binary '',NULL,'2026-06-02 14:31:36','2026-06-02 14:31:36'),(87,94,NULL,'2210','IVA a debito','LIABILITY','CREDIT',10,3,_binary '',_binary '',_binary '',NULL,'2026-06-02 14:31:36','2026-06-02 14:31:36'),(88,94,NULL,'2220','IVA a credito','ASSET','DEBIT',1,2,_binary '',_binary '',_binary '',NULL,'2026-06-02 14:31:36','2026-06-02 14:31:36'),(89,94,NULL,'3000','Patrimonio netto','EQUITY','CREDIT',NULL,1,_binary '',_binary '',_binary '',NULL,'2026-06-02 14:31:36','2026-06-02 14:31:36'),(90,94,NULL,'4000','Ricavi','REVENUE','CREDIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-06-02 14:31:36','2026-06-02 14:31:36'),(91,94,NULL,'4100','Ricavi da vendite','REVENUE','CREDIT',14,2,_binary '',_binary '',_binary '',NULL,'2026-06-02 14:31:36','2026-06-02 14:31:36'),(92,94,NULL,'5000','Costi','COST','DEBIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-06-02 14:31:36','2026-06-02 14:31:36'),(93,94,NULL,'5100','Acquisti merci','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-06-02 14:31:36','2026-06-02 14:31:36'),(94,94,NULL,'5200','Costi per servizi','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-06-02 14:31:36','2026-06-02 14:31:36'),(95,94,NULL,'5300','Spese bancarie','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-06-02 14:31:36','2026-06-02 14:31:36'),(96,95,NULL,'1000','Attività','ASSET','DEBIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-06-03 09:17:26','2026-06-03 09:17:26'),(97,95,NULL,'1100','Disponibilità liquide','ASSET','DEBIT',1,2,_binary '\0',_binary '',_binary '',NULL,'2026-06-03 09:17:26','2026-06-03 09:17:26'),(98,95,NULL,'1110','Cassa','ASSET','DEBIT',2,3,_binary '',_binary '',_binary '',NULL,'2026-06-03 09:17:26','2026-06-03 09:17:26'),(99,95,NULL,'1120','Banca','ASSET','DEBIT',2,3,_binary '',_binary '',_binary '',NULL,'2026-06-03 09:17:26','2026-06-03 09:17:26'),(100,95,NULL,'1200','Crediti commerciali','ASSET','DEBIT',1,2,_binary '\0',_binary '',_binary '',NULL,'2026-06-03 09:17:26','2026-06-03 09:17:26'),(101,95,NULL,'1210','Crediti verso clienti','ASSET','DEBIT',5,3,_binary '',_binary '',_binary '',NULL,'2026-06-03 09:17:26','2026-06-03 09:17:26'),(102,95,NULL,'2000','Passività','LIABILITY','CREDIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-06-03 09:17:26','2026-06-03 09:17:26'),(103,95,NULL,'2100','Debiti commerciali','LIABILITY','CREDIT',7,2,_binary '\0',_binary '',_binary '',NULL,'2026-06-03 09:17:26','2026-06-03 09:17:26'),(104,95,NULL,'2110','Debiti verso fornitori','LIABILITY','CREDIT',8,3,_binary '',_binary '',_binary '',NULL,'2026-06-03 09:17:26','2026-06-03 09:17:26'),(105,95,NULL,'2200','Debiti tributari','LIABILITY','CREDIT',7,2,_binary '\0',_binary '',_binary '',NULL,'2026-06-03 09:17:26','2026-06-03 09:17:26'),(106,95,NULL,'2210','IVA a debito','LIABILITY','CREDIT',10,3,_binary '',_binary '',_binary '',NULL,'2026-06-03 09:17:26','2026-06-03 09:17:26'),(107,95,NULL,'2220','IVA a credito','ASSET','DEBIT',1,2,_binary '',_binary '',_binary '',NULL,'2026-06-03 09:17:26','2026-06-03 09:17:26'),(108,95,NULL,'3000','Patrimonio netto','EQUITY','CREDIT',NULL,1,_binary '',_binary '',_binary '',NULL,'2026-06-03 09:17:26','2026-06-03 09:17:26'),(109,95,NULL,'4000','Ricavi','REVENUE','CREDIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-06-03 09:17:26','2026-06-03 09:17:26'),(110,95,NULL,'4100','Ricavi da vendite','REVENUE','CREDIT',14,2,_binary '',_binary '',_binary '',NULL,'2026-06-03 09:17:26','2026-06-03 09:17:26'),(111,95,NULL,'5000','Costi','COST','DEBIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-06-03 09:17:26','2026-06-03 09:17:26'),(112,95,NULL,'5100','Acquisti merci','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-06-03 09:17:26','2026-06-03 09:17:26'),(113,95,NULL,'5200','Costi per servizi','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-06-03 09:17:26','2026-06-03 09:17:26'),(114,95,NULL,'5300','Spese bancarie','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-06-03 09:17:26','2026-06-03 09:17:26'),(115,96,NULL,'1000','Attività','ASSET','DEBIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-06-03 17:37:41','2026-06-03 17:37:41'),(116,96,NULL,'1100','Disponibilità liquide','ASSET','DEBIT',1,2,_binary '\0',_binary '',_binary '',NULL,'2026-06-03 17:37:41','2026-06-03 17:37:41'),(117,96,NULL,'1110','Cassa','ASSET','DEBIT',2,3,_binary '',_binary '',_binary '',NULL,'2026-06-03 17:37:41','2026-06-03 17:37:41'),(118,96,NULL,'1120','Banca','ASSET','DEBIT',2,3,_binary '',_binary '',_binary '',NULL,'2026-06-03 17:37:41','2026-06-03 17:37:41'),(119,96,NULL,'1200','Crediti commerciali','ASSET','DEBIT',1,2,_binary '\0',_binary '',_binary '',NULL,'2026-06-03 17:37:41','2026-06-03 17:37:41'),(120,96,NULL,'1210','Crediti verso clienti','ASSET','DEBIT',5,3,_binary '',_binary '',_binary '',NULL,'2026-06-03 17:37:41','2026-06-03 17:37:41'),(121,96,NULL,'2000','Passività','LIABILITY','CREDIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-06-03 17:37:41','2026-06-03 17:37:41'),(122,96,NULL,'2100','Debiti commerciali','LIABILITY','CREDIT',7,2,_binary '\0',_binary '',_binary '',NULL,'2026-06-03 17:37:41','2026-06-03 17:37:41'),(123,96,NULL,'2110','Debiti verso fornitori','LIABILITY','CREDIT',8,3,_binary '',_binary '',_binary '',NULL,'2026-06-03 17:37:41','2026-06-03 17:37:41'),(124,96,NULL,'2200','Debiti tributari','LIABILITY','CREDIT',7,2,_binary '\0',_binary '',_binary '',NULL,'2026-06-03 17:37:41','2026-06-03 17:37:41'),(125,96,NULL,'2210','IVA a debito','LIABILITY','CREDIT',10,3,_binary '',_binary '',_binary '',NULL,'2026-06-03 17:37:41','2026-06-03 17:37:41'),(126,96,NULL,'2220','IVA a credito','ASSET','DEBIT',1,2,_binary '',_binary '',_binary '',NULL,'2026-06-03 17:37:41','2026-06-03 17:37:41'),(127,96,NULL,'3000','Patrimonio netto','EQUITY','CREDIT',NULL,1,_binary '',_binary '',_binary '',NULL,'2026-06-03 17:37:41','2026-06-03 17:37:41'),(128,96,NULL,'4000','Ricavi','REVENUE','CREDIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-06-03 17:37:41','2026-06-03 17:37:41'),(129,96,NULL,'4100','Ricavi da vendite','REVENUE','CREDIT',14,2,_binary '',_binary '',_binary '',NULL,'2026-06-03 17:37:41','2026-06-03 17:37:41'),(130,96,NULL,'5000','Costi','COST','DEBIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-06-03 17:37:41','2026-06-03 17:37:41'),(131,96,NULL,'5100','Acquisti merci','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-06-03 17:37:41','2026-06-03 17:37:41'),(132,96,NULL,'5200','Costi per servizi','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-06-03 17:37:41','2026-06-03 17:37:41'),(133,96,NULL,'5300','Spese bancarie','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-06-03 17:37:41','2026-06-03 17:37:41'),(134,97,NULL,'1000','Attività','ASSET','DEBIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-06-04 08:51:45','2026-06-04 08:51:45'),(135,97,NULL,'1100','Disponibilità liquide','ASSET','DEBIT',1,2,_binary '\0',_binary '',_binary '',NULL,'2026-06-04 08:51:45','2026-06-04 08:51:45'),(136,97,NULL,'1110','Cassa','ASSET','DEBIT',2,3,_binary '',_binary '',_binary '',NULL,'2026-06-04 08:51:45','2026-06-04 08:51:45'),(137,97,NULL,'1120','Banca','ASSET','DEBIT',2,3,_binary '',_binary '',_binary '',NULL,'2026-06-04 08:51:45','2026-06-04 08:51:45'),(138,97,NULL,'1200','Crediti commerciali','ASSET','DEBIT',1,2,_binary '\0',_binary '',_binary '',NULL,'2026-06-04 08:51:45','2026-06-04 08:51:45'),(139,97,NULL,'1210','Crediti verso clienti','ASSET','DEBIT',5,3,_binary '',_binary '',_binary '',NULL,'2026-06-04 08:51:45','2026-06-04 08:51:45'),(140,97,NULL,'2000','Passività','LIABILITY','CREDIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-06-04 08:51:45','2026-06-04 08:51:45'),(141,97,NULL,'2100','Debiti commerciali','LIABILITY','CREDIT',7,2,_binary '\0',_binary '',_binary '',NULL,'2026-06-04 08:51:45','2026-06-04 08:51:45'),(142,97,NULL,'2110','Debiti verso fornitori','LIABILITY','CREDIT',8,3,_binary '',_binary '',_binary '',NULL,'2026-06-04 08:51:45','2026-06-04 08:51:45'),(143,97,NULL,'2200','Debiti tributari','LIABILITY','CREDIT',7,2,_binary '\0',_binary '',_binary '',NULL,'2026-06-04 08:51:45','2026-06-04 08:51:45'),(144,97,NULL,'2210','IVA a debito','LIABILITY','CREDIT',10,3,_binary '',_binary '',_binary '',NULL,'2026-06-04 08:51:45','2026-06-04 08:51:45'),(145,97,NULL,'2220','IVA a credito','ASSET','DEBIT',1,2,_binary '',_binary '',_binary '',NULL,'2026-06-04 08:51:45','2026-06-04 08:51:45'),(146,97,NULL,'3000','Patrimonio netto','EQUITY','CREDIT',NULL,1,_binary '',_binary '',_binary '',NULL,'2026-06-04 08:51:45','2026-06-04 08:51:45'),(147,97,NULL,'4000','Ricavi','REVENUE','CREDIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-06-04 08:51:45','2026-06-04 08:51:45'),(148,97,NULL,'4100','Ricavi da vendite','REVENUE','CREDIT',14,2,_binary '',_binary '',_binary '',NULL,'2026-06-04 08:51:45','2026-06-04 08:51:45'),(149,97,NULL,'5000','Costi','COST','DEBIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-06-04 08:51:45','2026-06-04 08:51:45'),(150,97,NULL,'5100','Acquisti merci','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-06-04 08:51:45','2026-06-04 08:51:45'),(151,97,NULL,'5200','Costi per servizi','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-06-04 08:51:45','2026-06-04 08:51:45'),(152,97,NULL,'5300','Spese bancarie','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-06-04 08:51:45','2026-06-04 08:51:45'),(153,98,NULL,'1000','Attività','ASSET','DEBIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-06-05 17:48:01','2026-06-05 17:48:01'),(154,98,NULL,'1100','Disponibilità liquide','ASSET','DEBIT',1,2,_binary '\0',_binary '',_binary '',NULL,'2026-06-05 17:48:01','2026-06-05 17:48:01'),(155,98,NULL,'1110','Cassa','ASSET','DEBIT',2,3,_binary '',_binary '',_binary '',NULL,'2026-06-05 17:48:01','2026-06-05 17:48:01'),(156,98,NULL,'1120','Banca','ASSET','DEBIT',2,3,_binary '',_binary '',_binary '',NULL,'2026-06-05 17:48:01','2026-06-05 17:48:01'),(157,98,NULL,'1200','Crediti commerciali','ASSET','DEBIT',1,2,_binary '\0',_binary '',_binary '',NULL,'2026-06-05 17:48:01','2026-06-05 17:48:01'),(158,98,NULL,'1210','Crediti verso clienti','ASSET','DEBIT',5,3,_binary '',_binary '',_binary '',NULL,'2026-06-05 17:48:01','2026-06-05 17:48:01'),(159,98,NULL,'2000','Passività','LIABILITY','CREDIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-06-05 17:48:01','2026-06-05 17:48:01'),(160,98,NULL,'2100','Debiti commerciali','LIABILITY','CREDIT',7,2,_binary '\0',_binary '',_binary '',NULL,'2026-06-05 17:48:01','2026-06-05 17:48:01'),(161,98,NULL,'2110','Debiti verso fornitori','LIABILITY','CREDIT',8,3,_binary '',_binary '',_binary '',NULL,'2026-06-05 17:48:01','2026-06-05 17:48:01'),(162,98,NULL,'2200','Debiti tributari','LIABILITY','CREDIT',7,2,_binary '\0',_binary '',_binary '',NULL,'2026-06-05 17:48:01','2026-06-05 17:48:01'),(163,98,NULL,'2210','IVA a debito','LIABILITY','CREDIT',10,3,_binary '',_binary '',_binary '',NULL,'2026-06-05 17:48:01','2026-06-05 17:48:01'),(164,98,NULL,'2220','IVA a credito','ASSET','DEBIT',1,2,_binary '',_binary '',_binary '',NULL,'2026-06-05 17:48:01','2026-06-05 17:48:01'),(165,98,NULL,'3000','Patrimonio netto','EQUITY','CREDIT',NULL,1,_binary '',_binary '',_binary '',NULL,'2026-06-05 17:48:01','2026-06-05 17:48:01'),(166,98,NULL,'4000','Ricavi','REVENUE','CREDIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-06-05 17:48:01','2026-06-05 17:48:01'),(167,98,NULL,'4100','Ricavi da vendite','REVENUE','CREDIT',14,2,_binary '',_binary '',_binary '',NULL,'2026-06-05 17:48:01','2026-06-05 17:48:01'),(168,98,NULL,'5000','Costi','COST','DEBIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-06-05 17:48:01','2026-06-05 17:48:01'),(169,98,NULL,'5100','Acquisti merci','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-06-05 17:48:01','2026-06-05 17:48:01'),(170,98,NULL,'5200','Costi per servizi','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-06-05 17:48:01','2026-06-05 17:48:01'),(171,98,NULL,'5300','Spese bancarie','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-06-05 17:48:01','2026-06-05 17:48:01'),(172,99,NULL,'1000','Attività','ASSET','DEBIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-06-06 23:41:49','2026-06-06 23:41:49'),(173,99,NULL,'1100','Disponibilità liquide','ASSET','DEBIT',1,2,_binary '\0',_binary '',_binary '',NULL,'2026-06-06 23:41:49','2026-06-06 23:41:49'),(174,99,NULL,'1110','Cassa','ASSET','DEBIT',2,3,_binary '',_binary '',_binary '',NULL,'2026-06-06 23:41:49','2026-06-06 23:41:49'),(175,99,NULL,'1120','Banca','ASSET','DEBIT',2,3,_binary '',_binary '',_binary '',NULL,'2026-06-06 23:41:49','2026-06-06 23:41:49'),(176,99,NULL,'1200','Crediti commerciali','ASSET','DEBIT',1,2,_binary '\0',_binary '',_binary '',NULL,'2026-06-06 23:41:49','2026-06-06 23:41:49'),(177,99,NULL,'1210','Crediti verso clienti','ASSET','DEBIT',5,3,_binary '',_binary '',_binary '',NULL,'2026-06-06 23:41:49','2026-06-06 23:41:49'),(178,99,NULL,'2000','Passività','LIABILITY','CREDIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-06-06 23:41:49','2026-06-06 23:41:49'),(179,99,NULL,'2100','Debiti commerciali','LIABILITY','CREDIT',7,2,_binary '\0',_binary '',_binary '',NULL,'2026-06-06 23:41:49','2026-06-06 23:41:49'),(180,99,NULL,'2110','Debiti verso fornitori','LIABILITY','CREDIT',8,3,_binary '',_binary '',_binary '',NULL,'2026-06-06 23:41:49','2026-06-06 23:41:49'),(181,99,NULL,'2200','Debiti tributari','LIABILITY','CREDIT',7,2,_binary '\0',_binary '',_binary '',NULL,'2026-06-06 23:41:49','2026-06-06 23:41:49'),(182,99,NULL,'2210','IVA a debito','LIABILITY','CREDIT',10,3,_binary '',_binary '',_binary '',NULL,'2026-06-06 23:41:49','2026-06-06 23:41:49'),(183,99,NULL,'2220','IVA a credito','ASSET','DEBIT',1,2,_binary '',_binary '',_binary '',NULL,'2026-06-06 23:41:49','2026-06-06 23:41:49'),(184,99,NULL,'3000','Patrimonio netto','EQUITY','CREDIT',NULL,1,_binary '',_binary '',_binary '',NULL,'2026-06-06 23:41:49','2026-06-06 23:41:49'),(185,99,NULL,'4000','Ricavi','REVENUE','CREDIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-06-06 23:41:49','2026-06-06 23:41:49'),(186,99,NULL,'4100','Ricavi da vendite','REVENUE','CREDIT',14,2,_binary '',_binary '',_binary '',NULL,'2026-06-06 23:41:49','2026-06-06 23:41:49'),(187,99,NULL,'5000','Costi','COST','DEBIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-06-06 23:41:49','2026-06-06 23:41:49'),(188,99,NULL,'5100','Acquisti merci','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-06-06 23:41:49','2026-06-06 23:41:49'),(189,99,NULL,'5200','Costi per servizi','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-06-06 23:41:49','2026-06-06 23:41:49'),(190,99,NULL,'5300','Spese bancarie','COST','DEBIT',16,2,_binary '',_binary '',_binary '',NULL,'2026-06-06 23:41:49','2026-06-06 23:41:49'),(191,2,1,'1000','Attività','ASSET','DEBIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-10-07 21:14:38','2026-10-07 21:14:38'),(192,2,1,'1100','Disponibilità liquide','ASSET','DEBIT',191,2,_binary '\0',_binary '',_binary '',NULL,'2026-10-07 21:14:38','2026-10-07 21:14:38'),(193,2,1,'1110','Cassa','ASSET','DEBIT',192,3,_binary '',_binary '',_binary '',NULL,'2026-10-07 21:14:38','2026-10-07 21:14:38'),(194,2,1,'1120','Banca','ASSET','DEBIT',192,3,_binary '',_binary '',_binary '',NULL,'2026-10-07 21:14:38','2026-10-07 21:14:38'),(195,2,1,'1200','Crediti commerciali','ASSET','DEBIT',191,2,_binary '\0',_binary '',_binary '',NULL,'2026-10-07 21:14:38','2026-10-07 21:14:38'),(196,2,1,'1210','Crediti verso clienti','ASSET','DEBIT',195,3,_binary '',_binary '',_binary '',NULL,'2026-10-07 21:14:38','2026-10-07 21:14:38'),(197,2,1,'2000','Passività','LIABILITY','CREDIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-10-07 21:14:38','2026-10-07 21:14:38'),(198,2,1,'2100','Debiti commerciali','LIABILITY','CREDIT',197,2,_binary '\0',_binary '',_binary '',NULL,'2026-10-07 21:14:38','2026-10-07 21:14:38'),(199,2,1,'2110','Debiti verso fornitori','LIABILITY','CREDIT',198,3,_binary '',_binary '',_binary '',NULL,'2026-10-07 21:14:38','2026-10-07 21:14:38'),(200,2,1,'2200','Debiti tributari','LIABILITY','CREDIT',197,2,_binary '\0',_binary '',_binary '',NULL,'2026-10-07 21:14:38','2026-10-07 21:14:38'),(201,2,1,'2210','IVA a debito','LIABILITY','CREDIT',200,3,_binary '',_binary '',_binary '',NULL,'2026-10-07 21:14:38','2026-10-07 21:14:38'),(202,2,1,'2220','IVA a credito','ASSET','DEBIT',191,2,_binary '',_binary '',_binary '',NULL,'2026-10-07 21:14:38','2026-10-07 21:14:38'),(203,2,1,'3000','Patrimonio netto','EQUITY','CREDIT',NULL,1,_binary '',_binary '',_binary '',NULL,'2026-10-07 21:14:38','2026-10-07 21:14:38'),(204,2,1,'4000','Ricavi','REVENUE','CREDIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-10-07 21:14:38','2026-10-07 21:14:38'),(205,2,1,'4100','Ricavi da vendite','REVENUE','CREDIT',204,2,_binary '',_binary '',_binary '',NULL,'2026-10-07 21:14:38','2026-10-07 21:14:38'),(206,2,1,'5000','Costi','COST','DEBIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-10-07 21:14:38','2026-10-07 21:14:38'),(207,2,1,'5100','Acquisti merci','COST','DEBIT',206,2,_binary '',_binary '',_binary '',NULL,'2026-10-07 21:14:38','2026-10-07 21:14:38'),(208,2,1,'5200','Costi per servizi','COST','DEBIT',206,2,_binary '',_binary '',_binary '',NULL,'2026-10-07 21:14:38','2026-10-07 21:14:38'),(209,2,1,'5300','Spese bancarie','COST','DEBIT',206,2,_binary '',_binary '',_binary '',NULL,'2026-10-07 21:14:38','2026-10-07 21:14:38'),(210,2,3,'1000','Attività','ASSET','DEBIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-11-02 11:22:07','2026-11-02 11:22:07'),(211,2,3,'1100','Disponibilità liquide','ASSET','DEBIT',210,2,_binary '\0',_binary '',_binary '',NULL,'2026-11-02 11:22:07','2026-11-02 11:22:07'),(212,2,3,'1110','Cassa','ASSET','DEBIT',211,3,_binary '',_binary '',_binary '',NULL,'2026-11-02 11:22:07','2026-11-02 11:22:07'),(213,2,3,'1120','Banca','ASSET','DEBIT',211,3,_binary '',_binary '',_binary '',NULL,'2026-11-02 11:22:07','2026-11-02 11:22:07'),(214,2,3,'1200','Crediti commerciali','ASSET','DEBIT',210,2,_binary '\0',_binary '',_binary '',NULL,'2026-11-02 11:22:07','2026-11-02 11:22:07'),(215,2,3,'1210','Crediti verso clienti','ASSET','DEBIT',214,3,_binary '',_binary '',_binary '',NULL,'2026-11-02 11:22:07','2026-11-02 11:22:07'),(216,2,3,'2000','Passività','LIABILITY','CREDIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-11-02 11:22:07','2026-11-02 11:22:07'),(217,2,3,'2100','Debiti commerciali','LIABILITY','CREDIT',216,2,_binary '\0',_binary '',_binary '',NULL,'2026-11-02 11:22:07','2026-11-02 11:22:07'),(218,2,3,'2110','Debiti verso fornitori','LIABILITY','CREDIT',217,3,_binary '',_binary '',_binary '',NULL,'2026-11-02 11:22:07','2026-11-02 11:22:07'),(219,2,3,'2200','Debiti tributari','LIABILITY','CREDIT',216,2,_binary '\0',_binary '',_binary '',NULL,'2026-11-02 11:22:07','2026-11-02 11:22:07'),(220,2,3,'2210','IVA a debito','LIABILITY','CREDIT',219,3,_binary '',_binary '',_binary '',NULL,'2026-11-02 11:22:07','2026-11-02 11:22:07'),(221,2,3,'2220','IVA a credito','ASSET','DEBIT',210,2,_binary '',_binary '',_binary '',NULL,'2026-11-02 11:22:07','2026-11-02 11:22:07'),(222,2,3,'3000','Patrimonio netto','EQUITY','CREDIT',NULL,1,_binary '',_binary '',_binary '',NULL,'2026-11-02 11:22:07','2026-11-02 11:22:07'),(223,2,3,'4000','Ricavi','REVENUE','CREDIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-11-02 11:22:07','2026-11-02 11:22:07'),(224,2,3,'4100','Ricavi da vendite','REVENUE','CREDIT',223,2,_binary '',_binary '',_binary '',NULL,'2026-11-02 11:22:07','2026-11-02 11:22:07'),(225,2,3,'5000','Costi','COST','DEBIT',NULL,1,_binary '\0',_binary '',_binary '',NULL,'2026-11-02 11:22:07','2026-11-02 11:22:07'),(226,2,3,'5100','Acquisti merci','COST','DEBIT',225,2,_binary '',_binary '',_binary '',NULL,'2026-11-02 11:22:07','2026-11-02 11:22:07'),(227,2,3,'5200','Costi per servizi','COST','DEBIT',225,2,_binary '',_binary '',_binary '',NULL,'2026-11-02 11:22:07','2026-11-02 11:22:07'),(228,2,3,'5300','Spese bancarie','COST','DEBIT',225,2,_binary '',_binary '',_binary '',NULL,'2026-11-02 11:22:07','2026-11-02 11:22:07');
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
) ENGINE=InnoDB AUTO_INCREMENT=33 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `app_user`
--

LOCK TABLES `app_user` WRITE;
/*!40000 ALTER TABLE `app_user` DISABLE KEYS */;
INSERT INTO `app_user` VALUES (1,2,'Marco','Albasini','malbasini@gmail.com','$2a$10$mmbEQyI0be4kSy23m5uqzu1T/NA9iOHSVJcIbJA7eG6EAIORlfiDy','ACTIVE',_binary '','it','2026-10-08 01:14:38','2026-10-08 01:14:38'),(10,2,'Collaudo','MultiCompany','collaudo.multicompany1783@example.invalid','$2a$10$zHcSr5RVGe8oxlRp57I7k.e9uwLMJbUSfyvVjlhd2xhZXw7KvnB1O','ACTIVE',_binary '\0','it','2026-11-04 01:01:59','2026-11-04 01:01:59');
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
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `company`
--

LOCK TABLES `company` WRITE;
/*!40000 ALTER TABLE `company` DISABLE KEYS */;
INSERT INTO `company` VALUES (1,2,'DEMO','Azienda Demo','Azienda Demo',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'IT','EUR','it',1,'2026-10-12 15:01:57','2026-10-12 15:01:57'),(2,2,'TEST2','Azienda Test 2',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'IT','EUR','it',1,'2026-10-13 20:27:44','2026-10-13 20:27:44'),(3,2,'COLLAUDO01','Società Collaudo Gestiva V2',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'IT','EUR','it',1,'2026-11-02 12:22:07','2026-11-02 12:27:57');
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
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `company_settings`
--

LOCK TABLES `company_settings` WRITE;
/*!40000 ALTER TABLE `company_settings` DISABLE KEYS */;
INSERT INTO `company_settings` VALUES (1,2,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'2026-10-12 11:28:36','2026-10-12 15:28:36.000000',1),(2,2,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,22.00,30,30,'2026-10-14 15:31:33','2026-10-14 19:31:32.561316',2),(3,2,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,22.00,30,30,'2026-11-02 11:22:07','2026-11-02 12:22:07.103665',3);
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
) ENGINE=InnoDB AUTO_INCREMENT=7 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `credit_note`
--

LOCK TABLES `credit_note` WRITE;
/*!40000 ALTER TABLE `credit_note` DISABLE KEYS */;
INSERT INTO `credit_note` VALUES (1,2,3,'SUPPLIER','SCN-00001','2026-11-10',35,1,'REGISTERED','EUR','Collaudo V9 - storno completo fattura SI-00001',NULL,51.84,11.40,63.24,'2026-11-10 00:05:02','2026-11-10 00:08:52'),(2,2,3,'SUPPLIER','SCN-00002','2026-11-10',36,1,'REGISTERED','EUR','Collaudo V9 - storno parziale 0,300 BOX fattura SI-00002',NULL,19.44,4.28,23.72,'2026-11-10 00:36:21','2026-11-10 00:41:09'),(3,2,3,'SUPPLIER','SCN-00003','2026-11-10',36,1,'DRAFT','EUR','Collaudo V9 - verifica blocco sovrastorno SI-00002.',NULL,32.40,7.13,39.53,'2026-11-10 01:05:57','2026-11-10 01:05:57'),(4,2,3,'SUPPLIER','SCN-00004','2026-11-10',36,1,'REGISTERED','EUR','Collaudo V9 - storno residuo esatto 0,400 BOX SI-00002.',NULL,25.92,5.70,31.62,'2026-11-10 02:06:05','2026-11-10 02:08:10'),(5,2,3,'CUSTOMER','CCN-00001','2026-11-13',3,1,'DRAFT','EUR','Rettifica parziale di 1 PZ - collaudo CCN Gestiva V2.',NULL,59.67,16.83,76.50,'2026-11-13 21:25:58','2026-11-13 21:25:58'),(6,2,3,'CUSTOMER','CCN-00002','2026-11-13',3,1,'REGISTERED','EUR','Rettifica parziale 1 PZ - verifica calcolo IVA corretto - Gestiva V2',NULL,76.50,16.83,93.33,'2026-11-13 22:14:48','2026-11-13 22:19:54');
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
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `credit_note_financial_position`
--

LOCK TABLES `credit_note_financial_position` WRITE;
/*!40000 ALTER TABLE `credit_note_financial_position` DISABLE KEYS */;
INSERT INTO `credit_note_financial_position` VALUES (1,2,3,1,'SUPPLIER','EUR',63.24,0.00,0.00,63.24,'OPEN','2026-11-10 00:08:53','2026-11-10 00:08:53'),(2,2,3,2,'SUPPLIER','EUR',23.72,10.00,0.00,13.72,'PARTIALLY_SETTLED','2026-11-10 00:41:09','2026-11-12 00:31:10'),(3,2,3,4,'SUPPLIER','EUR',31.62,0.00,0.00,31.62,'OPEN','2026-11-10 02:08:10','2026-11-10 02:08:10'),(4,2,3,6,'CUSTOMER','EUR',93.33,20.00,0.00,73.33,'PARTIALLY_SETTLED','2026-11-13 22:19:55','2026-11-14 18:15:01');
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
) ENGINE=InnoDB AUTO_INCREMENT=7 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `credit_note_line`
--

LOCK TABLES `credit_note_line` WRITE;
/*!40000 ALTER TABLE `credit_note_line` DISABLE KEYS */;
INSERT INTO `credit_note_line` VALUES (1,2,3,1,29,1,1,'Radiatore di prova Gestiva V2',0.800,'BOX',9,'BOX','PZ',10.000000,72.00,10.00,22.00,51.84,11.40,63.24,'2026-11-10 00:05:02','2026-11-10 00:05:02'),(2,2,3,2,30,1,1,'Radiatore di prova Gestiva V2',0.300,'BOX',9,'BOX','PZ',10.000000,72.00,10.00,22.00,19.44,4.28,23.72,'2026-11-10 00:36:21','2026-11-10 00:36:21'),(3,2,3,3,30,1,1,'Radiatore di prova Gestiva V2',0.500,'BOX',9,'BOX','PZ',10.000000,72.00,10.00,22.00,32.40,7.13,39.53,'2026-11-10 01:05:57','2026-11-10 01:05:57'),(4,2,3,4,30,1,1,'Radiatore di prova Gestiva V2',0.400,'BOX',9,'BOX','PZ',10.000000,72.00,10.00,22.00,25.92,5.70,31.62,'2026-11-10 02:06:05','2026-11-10 02:06:05'),(5,2,3,5,3,1,1,'Radiatore di prova Gestiva V2',1.000,'PZ',1,'PZ','PZ',1.000000,85.00,10.00,22.00,59.67,16.83,76.50,'2026-11-13 21:25:58','2026-11-13 21:25:58'),(6,2,3,6,3,1,1,'Radiatore di prova Gestiva V2',1.000,'PZ',1,'PZ','PZ',1.000000,85.00,10.00,22.00,76.50,16.83,93.33,'2026-11-13 22:14:48','2026-11-13 22:14:48');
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
INSERT INTO `customer` VALUES (1,2,'Cliente Demo Gestiva V2',NULL,NULL,'cliente.demo@example.com','0612345678','PERSON','ACTIVE','2026-10-31 22:21:18','2026-10-31 22:21:18','Via delle Prove 10','Roma','05100','IT');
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
INSERT INTO `customer_credit_note_compensation` VALUES (1,2,3,4,9,'e906b41b-7e7c-477b-beb8-d6170185078f','2026-11-14',20.00,'Collaudo V11 - compensazione parziale CCN-00002.','2026-11-14 18:15:01','2026-11-14 18:15:01');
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
) ENGINE=InnoDB AUTO_INCREMENT=13 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `delivery_note`
--

LOCK TABLES `delivery_note` WRITE;
/*!40000 ALTER TABLE `delivery_note` DISABLE KEYS */;
INSERT INTO `delivery_note` VALUES (1,2,1,1,1,'DDT-00001','2026-10-31','ISSUED','Vendita','Franco',NULL,'EUR',144.00,31.68,175.68,NULL,'2026-10-31 21:11:04','2026-10-31 21:11:04',1,NULL),(2,2,1,2,1,'DDT-00002','2026-11-01','ISSUED','Vendita','Franco',NULL,'EUR',144.00,31.68,175.68,NULL,'2026-11-01 13:28:35','2026-11-01 13:28:35',1,NULL),(3,2,3,3,1,'DDT-00001','2026-11-13','ISSUED','Vendita','Franco',NULL,'EUR',153.00,33.66,186.66,NULL,'2026-11-13 19:58:30','2026-11-13 19:58:30',2,NULL),(12,2,3,12,1,'DDT-00002','2026-11-21','ISSUED','Vendita','Franco',NULL,'EUR',85.00,18.70,103.70,NULL,'2026-11-21 03:57:46','2026-11-21 03:57:46',2,2);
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
) ENGINE=InnoDB AUTO_INCREMENT=13 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `delivery_note_line`
--

LOCK TABLES `delivery_note_line` WRITE;
/*!40000 ALTER TABLE `delivery_note_line` DISABLE KEYS */;
INSERT INTO `delivery_note_line` VALUES (1,2,1,1,1,1,'Radiatore di prova Gestiva V2',2.000,'BOX',80.00,10.00,22.00,31.68,144.00,1,9,'PZ',10.000000),(2,2,1,2,2,1,'Radiatore di prova Gestiva V2',2.000,'BOX',80.00,10.00,22.00,31.68,144.00,1,9,'PZ',10.000000),(3,2,3,3,3,1,'Radiatore di prova Gestiva V2',2.000,'PZ',85.00,10.00,22.00,33.66,153.00,1,1,'PZ',1.000000),(12,2,3,12,12,1,'Radiatore di prova Gestiva V2',1.000,'PZ',85.00,0.00,22.00,18.70,85.00,1,1,'PZ',1.000000);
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
) ENGINE=InnoDB AUTO_INCREMENT=32 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `document_sequence`
--

LOCK TABLES `document_sequence` WRITE;
/*!40000 ALTER TABLE `document_sequence` DISABLE KEYS */;
INSERT INTO `document_sequence` VALUES (1,2,1,'QUOTE','QUO-',3,5,'2026-11-01 13:17:34','2026-10-23 01:30:50'),(2,2,1,'SALES_ORDER','SO-',3,5,'2026-11-01 13:52:28','2026-10-23 01:30:50'),(3,2,1,'DELIVERY_NOTE','DDT-',3,5,'2026-11-01 14:28:35','2026-10-23 01:30:50'),(4,2,1,'SALES_INVOICE','INV-',3,5,'2026-11-01 14:42:54','2026-10-23 01:30:50'),(5,2,1,'PURCHASE_ORDER','PO-',4,5,'2026-10-31 19:06:22','2026-10-23 01:30:50'),(6,2,1,'GOODS_RECEIPT','GR-',3,5,'2026-10-31 19:10:08','2026-10-23 01:30:50'),(7,2,1,'SUPPLIER_INVOICE','SI-',3,5,'2026-10-31 19:12:04','2026-10-23 01:30:50'),(8,2,1,'JOURNAL_ENTRY','JE-',5,5,'2026-11-01 14:42:54','2026-10-23 01:30:50'),(9,2,2,'QUOTE','QUO-',1,5,'2026-10-23 01:30:50','2026-10-23 01:30:50'),(10,2,2,'SALES_ORDER','SO-',1,5,'2026-10-23 01:30:50','2026-10-23 01:30:50'),(11,2,2,'DELIVERY_NOTE','DDT-',1,5,'2026-10-23 01:30:50','2026-10-23 01:30:50'),(12,2,2,'SALES_INVOICE','TEST-INV-',1,5,'2026-10-23 01:30:50','2026-10-23 01:30:50'),(13,2,2,'PURCHASE_ORDER','PO-',1,5,'2026-10-23 01:30:50','2026-10-23 01:30:50'),(14,2,2,'GOODS_RECEIPT','GR-',1,5,'2026-10-23 01:30:50','2026-10-23 01:30:50'),(15,2,2,'SUPPLIER_INVOICE','SI-',1,5,'2026-10-23 01:30:50','2026-10-23 01:30:50'),(16,2,2,'JOURNAL_ENTRY','JE-',1,5,'2026-10-23 01:30:50','2026-10-23 01:30:50'),(17,2,3,'QUOTE','QUO-',3,5,'2026-11-21 04:27:17','2026-11-02 11:22:07'),(18,2,3,'SALES_ORDER','SO-',3,5,'2026-11-21 04:28:49','2026-11-02 11:22:07'),(19,2,3,'DELIVERY_NOTE','DDT-',3,5,'2026-11-21 04:57:46','2026-11-02 11:22:07'),(20,2,3,'SALES_INVOICE','INV-',2,5,'2026-11-13 21:17:16','2026-11-02 11:22:07'),(21,2,3,'PURCHASE_ORDER','PO-',6,5,'2026-11-21 04:51:23','2026-11-02 11:22:07'),(22,2,3,'GOODS_RECEIPT','GR-',7,5,'2026-11-19 17:06:50','2026-11-02 11:22:07'),(23,2,3,'SUPPLIER_INVOICE','SI-',6,5,'2026-11-20 15:02:03','2026-11-02 11:22:07'),(24,2,3,'JOURNAL_ENTRY','JE-',18,5,'2026-11-20 15:26:07','2026-11-02 11:22:07'),(25,2,1,'CUSTOMER_CREDIT_NOTE','CCN-',1,5,'2026-11-09 23:45:53','2026-11-09 23:45:53'),(26,2,1,'SUPPLIER_CREDIT_NOTE','SCN-',1,5,'2026-11-09 23:45:53','2026-11-09 23:45:53'),(27,2,2,'CUSTOMER_CREDIT_NOTE','CCN-',1,5,'2026-11-09 23:45:53','2026-11-09 23:45:53'),(28,2,2,'SUPPLIER_CREDIT_NOTE','SCN-',1,5,'2026-11-09 23:45:53','2026-11-09 23:45:53'),(29,2,3,'CUSTOMER_CREDIT_NOTE','CCN-',3,5,'2026-11-13 22:14:48','2026-11-09 23:45:53'),(30,2,3,'SUPPLIER_CREDIT_NOTE','SCN-',5,5,'2026-11-10 02:06:05','2026-11-09 23:45:53');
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
) ENGINE=InnoDB AUTO_INCREMENT=60 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `goods_receipt`
--

LOCK TABLES `goods_receipt` WRITE;
/*!40000 ALTER TABLE `goods_receipt` DISABLE KEYS */;
INSERT INTO `goods_receipt` VALUES (1,2,1,'GR-00001','2026-10-27',2,1,'Ricezione automatica da ordine fornitore PO-00002','2026-10-27 21:55:05','2026-10-27 21:55:05',1,NULL),(2,2,1,'GR-00002','2026-10-31',3,1,'Ricezione automatica da ordine fornitore PO-00003','2026-10-31 19:10:08','2026-10-31 19:10:08',1,NULL),(54,2,3,'GR-00001','2026-11-06',33,1,'Ricezione automatica da ordine fornitore PO-00001','2026-11-06 02:13:53','2026-11-06 02:13:53',2,NULL),(55,2,3,'GR-00002','2026-11-06',34,1,NULL,'2026-11-06 03:17:47','2026-11-06 03:17:47',2,NULL),(56,2,3,'GR-00003','2026-11-06',34,1,NULL,'2026-11-06 03:30:45','2026-11-06 03:30:45',2,NULL),(57,2,3,'GR-00004','2026-11-06',34,1,NULL,'2026-11-06 03:41:13','2026-11-06 03:41:13',2,NULL),(58,2,3,'GR-00005','2026-11-12',35,1,'Ricezione automatica da ordine fornitore PO-00003','2026-11-12 00:16:25','2026-11-12 00:16:25',2,NULL),(59,2,3,'GR-00006','2026-11-19',36,1,NULL,'2026-11-19 17:06:50','2026-11-19 17:06:50',2,2);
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
) ENGINE=InnoDB AUTO_INCREMENT=54 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `goods_receipt_line`
--

LOCK TABLES `goods_receipt_line` WRITE;
/*!40000 ALTER TABLE `goods_receipt_line` DISABLE KEYS */;
INSERT INTO `goods_receipt_line` VALUES (1,2,1,1,2,1,'Radiatore di prova Gestiva V2',20.000,'2026-10-27 21:55:05','2026-10-27 21:55:05',7.2000,144.0000),(2,2,2,1,3,1,'Radiatore di prova Gestiva V2',20.000,'2026-10-31 19:10:08','2026-10-31 19:10:08',7.2000,144.0000),(48,2,54,1,33,1,'Radiatore di prova Gestiva V2',20.000,'2026-11-06 02:13:53','2026-11-06 02:13:53',6.4800,129.6000),(49,2,55,1,34,1,'Radiatore di prova Gestiva V2',8.000,'2026-11-06 03:17:47','2026-11-06 03:17:47',6.4800,51.8400),(50,2,56,1,34,1,'Radiatore di prova Gestiva V2',7.000,'2026-11-06 03:30:45','2026-11-06 03:30:45',6.4800,45.3600),(51,2,57,1,34,1,'Radiatore di prova Gestiva V2',5.000,'2026-11-06 03:41:13','2026-11-06 03:41:13',6.4800,32.4000),(52,2,58,1,35,1,'Radiatore di prova Gestiva V2',10.000,'2026-11-12 00:16:25','2026-11-12 00:16:25',6.4800,64.8000),(53,2,59,1,36,1,'Radiatore di prova Gestiva V2',1.000,'2026-11-19 17:06:50','2026-11-19 17:06:50',7.2000,7.2000);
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
) ENGINE=InnoDB AUTO_INCREMENT=25 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `inventory_layer`
--

LOCK TABLES `inventory_layer` WRITE;
/*!40000 ALTER TABLE `inventory_layer` DISABLE KEYS */;
INSERT INTO `inventory_layer` VALUES (1,2,1,1,NULL,1,NULL,1,'2026-10-27',20.000,0.000,7.2000,_binary '','2026-10-27 21:55:05','2026-10-31 22:11:04'),(2,2,1,1,NULL,1,NULL,2,'2026-10-31',20.000,0.000,7.2000,_binary '','2026-10-31 19:10:08','2026-11-01 14:28:35'),(15,2,3,2,NULL,1,NULL,17,'2026-11-06',20.000,13.000,6.4800,_binary '\0','2026-11-06 02:13:53','2026-11-26 22:34:04'),(16,2,3,2,NULL,1,NULL,18,'2026-11-06',8.000,8.000,6.4800,_binary '\0','2026-11-06 03:17:47','2026-11-06 03:17:47'),(17,2,3,2,NULL,1,NULL,19,'2026-11-06',7.000,7.000,6.4800,_binary '\0','2026-11-06 03:30:45','2026-11-06 03:30:45'),(18,2,3,2,NULL,1,NULL,20,'2026-11-06',5.000,5.000,6.4800,_binary '\0','2026-11-06 03:41:13','2026-11-06 03:41:13'),(19,2,3,2,NULL,1,NULL,21,'2026-11-12',10.000,10.000,6.4800,_binary '\0','2026-11-12 00:16:25','2026-11-12 00:16:25'),(20,2,3,2,2,1,NULL,23,'2026-11-19',1.000,0.000,7.2000,_binary '','2026-11-19 17:06:50','2026-11-21 04:57:46'),(21,2,3,2,1,1,NULL,31,'2026-11-21',1.000,0.000,7.2000,_binary '','2026-11-21 16:52:40','2026-11-21 17:04:36'),(22,2,3,2,1,1,NULL,33,'2026-11-25',5.000,4.000,10.0000,_binary '\0','2026-11-25 19:18:36','2026-11-25 19:28:58'),(23,2,3,2,2,1,NULL,35,'2026-11-25',1.000,1.000,10.0000,_binary '\0','2026-11-25 19:28:58','2026-11-25 19:28:58'),(24,2,3,2,1,1,NULL,37,'2026-11-06',5.000,5.000,6.4800,_binary '\0','2026-11-26 22:34:04','2026-11-26 22:34:04');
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
) ENGINE=InnoDB AUTO_INCREMENT=18 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `inventory_layer_consumption`
--

LOCK TABLES `inventory_layer_consumption` WRITE;
/*!40000 ALTER TABLE `inventory_layer_consumption` DISABLE KEYS */;
INSERT INTO `inventory_layer_consumption` VALUES (1,2,1,1,3,1,20.000,7.2000,144.0000,'2026-10-31 22:11:04','2026-10-31 22:11:04'),(2,2,1,1,4,2,20.000,7.2000,144.0000,'2026-11-01 14:28:35','2026-11-01 14:28:35'),(7,2,3,2,22,15,2.000,6.4800,12.9600,'2026-11-13 20:58:30','2026-11-13 20:58:30'),(14,2,3,2,30,20,1.000,7.2000,7.2000,'2026-11-21 04:57:46','2026-11-21 04:57:46'),(15,2,3,2,32,21,1.000,7.2000,7.2000,'2026-11-21 17:04:36','2026-11-21 17:04:36'),(16,2,3,2,34,22,1.000,10.0000,10.0000,'2026-11-25 19:28:58','2026-11-25 19:28:58'),(17,2,3,2,36,15,5.000,6.4800,32.4000,'2026-11-26 22:34:04','2026-11-26 22:34:04');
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
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `inventory_location_transfer`
--

LOCK TABLES `inventory_location_transfer` WRITE;
/*!40000 ALTER TABLE `inventory_location_transfer` DISABLE KEYS */;
INSERT INTO `inventory_location_transfer` VALUES (1,2,3,2,1,NULL,1,2,1.000,'2026-11-25','153e885c-1fcf-4e08-8689-8a01cf7124d9','POSTED',34,35,'Primo trasferimento FIFO V12 - collaudo frontend','2026-11-25 19:28:58','2026-11-25 19:28:58'),(2,2,3,2,1,NULL,NULL,1,5.000,'2026-11-26','56b8b548-16a1-40d4-9f93-eb22dd84b88a','POSTED',36,37,'Collaudo V13 - assegnazione scorte senza ubicazione','2026-11-26 22:34:04','2026-11-26 22:34:04');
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
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `inventory_location_transfer_allocation`
--

LOCK TABLES `inventory_location_transfer_allocation` WRITE;
/*!40000 ALTER TABLE `inventory_location_transfer_allocation` DISABLE KEYS */;
INSERT INTO `inventory_location_transfer_allocation` VALUES (1,2,3,2,1,22,23,1.000,10.0000,'2026-11-25','2026-11-25 19:28:58','2026-11-25 19:28:58'),(2,2,3,2,2,15,24,5.000,6.4800,'2026-11-06','2026-11-26 22:34:04','2026-11-26 22:34:04');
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
) ENGINE=InnoDB AUTO_INCREMENT=38 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `inventory_movement`
--

LOCK TABLES `inventory_movement` WRITE;
/*!40000 ALTER TABLE `inventory_movement` DISABLE KEYS */;
INSERT INTO `inventory_movement` VALUES (1,2,1,1,NULL,'2026-10-27','IN','PURCHASE_RECEIPT',20.000,7.2000,144.0000,'GOODS_RECEIPT',1,'Carico da ricevimento merci GR-00001',_binary '\0',NULL,'2026-10-27 21:55:05','2026-10-27 21:55:05',1,NULL),(2,2,1,1,NULL,'2026-10-31','IN','PURCHASE_RECEIPT',20.000,7.2000,144.0000,'GOODS_RECEIPT',2,'Carico da ricevimento merci GR-00002',_binary '\0',NULL,'2026-10-31 19:10:08','2026-10-31 19:10:08',1,NULL),(3,2,1,1,NULL,'2026-10-31','OUT','SALES_DELIVERY',20.000,7.2000,144.0000,'DELIVERY_NOTE',1,'Scarico da DDT DDT-00001',_binary '\0',NULL,'2026-10-31 22:11:04','2026-10-31 22:11:04',1,NULL),(4,2,1,1,NULL,'2026-11-01','OUT','SALES_DELIVERY',20.000,7.2000,144.0000,'DELIVERY_NOTE',2,'Scarico da DDT DDT-00002',_binary '\0',NULL,'2026-11-01 14:28:35','2026-11-01 14:28:35',1,NULL),(17,2,3,1,NULL,'2026-11-06','IN','PURCHASE_RECEIPT',20.000,6.4800,129.6000,'GOODS_RECEIPT',54,'Carico da ricevimento merci GR-00001',_binary '\0',NULL,'2026-11-06 02:13:53','2026-11-06 02:13:53',2,NULL),(18,2,3,1,NULL,'2026-11-06','IN','PURCHASE_RECEIPT',8.000,6.4800,51.8400,'GOODS_RECEIPT',55,'Carico da ricevimento merci GR-00002',_binary '\0',NULL,'2026-11-06 03:17:47','2026-11-06 03:17:47',2,NULL),(19,2,3,1,NULL,'2026-11-06','IN','PURCHASE_RECEIPT',7.000,6.4800,45.3600,'GOODS_RECEIPT',56,'Carico da ricevimento merci GR-00003',_binary '\0',NULL,'2026-11-06 03:30:45','2026-11-06 03:30:45',2,NULL),(20,2,3,1,NULL,'2026-11-06','IN','PURCHASE_RECEIPT',5.000,6.4800,32.4000,'GOODS_RECEIPT',57,'Carico da ricevimento merci GR-00004',_binary '\0',NULL,'2026-11-06 03:41:13','2026-11-06 03:41:13',2,NULL),(21,2,3,1,NULL,'2026-11-12','IN','PURCHASE_RECEIPT',10.000,6.4800,64.8000,'GOODS_RECEIPT',58,'Carico da ricevimento merci GR-00005',_binary '\0',NULL,'2026-11-12 00:16:25','2026-11-12 00:16:25',2,NULL),(22,2,3,1,NULL,'2026-11-13','OUT','SALES_DELIVERY',2.000,6.4800,12.9600,'DELIVERY_NOTE',3,'Scarico da DDT DDT-00001',_binary '\0',NULL,'2026-11-13 20:58:30','2026-11-13 20:58:30',2,NULL),(23,2,3,1,NULL,'2026-11-19','IN','PURCHASE_RECEIPT',1.000,7.2000,7.2000,'GOODS_RECEIPT',59,'Carico da ricevimento merci GR-00006',_binary '\0',NULL,'2026-11-19 17:06:50','2026-11-19 17:06:50',2,2),(30,2,3,1,NULL,'2026-11-21','OUT','SALES_DELIVERY',1.000,7.2000,7.2000,'DELIVERY_NOTE',12,'Scarico da DDT DDT-00002',_binary '\0',NULL,'2026-11-21 04:57:46','2026-11-21 04:57:46',2,2),(31,2,3,1,NULL,'2026-11-21','ADJUSTMENT_IN','MANUAL_ADJUSTMENT_IN',1.000,7.2000,7.2000,'MANUAL_INVENTORY',NULL,'COLLAUDO-AKD-RETTIFICA-IN-U1',_binary '\0',NULL,'2026-11-21 16:52:40','2026-11-21 16:52:40',2,1),(32,2,3,1,NULL,'2026-11-21','ADJUSTMENT_OUT','MANUAL_ADJUSTMENT_OUT',1.000,7.2000,7.2000,'MANUAL_INVENTORY',NULL,'COLLAUDO-AKO-RETTIFICA-OUT-U1',_binary '\0',NULL,'2026-11-21 17:04:36','2026-11-21 17:04:36',2,1),(33,2,3,1,NULL,'2026-11-25','ADJUSTMENT_IN','MANUAL_ADJUSTMENT_IN',5.000,10.0000,50.0000,'MANUAL_INVENTORY',NULL,'Carico iniziale per collaudo trasferimenti FIFO V12',_binary '\0',NULL,'2026-11-25 19:18:36','2026-11-25 19:18:36',2,1),(34,2,3,1,NULL,'2026-11-25','OUT','LOCATION_TRANSFER_OUT',1.000,10.0000,10.0000,'LOCATION_TRANSFER',1,'Primo trasferimento FIFO V12 - collaudo frontend',_binary '\0',NULL,'2026-11-25 19:28:58','2026-11-25 19:28:58',2,1),(35,2,3,1,NULL,'2026-11-25','IN','LOCATION_TRANSFER_IN',1.000,10.0000,10.0000,'LOCATION_TRANSFER',1,'Primo trasferimento FIFO V12 - collaudo frontend',_binary '\0',NULL,'2026-11-25 19:28:58','2026-11-25 19:28:58',2,2),(36,2,3,1,NULL,'2026-11-26','OUT','LOCATION_TRANSFER_OUT',5.000,6.4800,32.4000,'LOCATION_TRANSFER',2,'Collaudo V13 - assegnazione scorte senza ubicazione',_binary '\0',NULL,'2026-11-26 22:34:04','2026-11-26 22:34:04',2,NULL),(37,2,3,1,NULL,'2026-11-26','IN','LOCATION_TRANSFER_IN',5.000,6.4800,32.4000,'LOCATION_TRANSFER',2,'Collaudo V13 - assegnazione scorte senza ubicazione',_binary '\0',NULL,'2026-11-26 22:34:04','2026-11-26 22:34:04',2,1);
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
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `invoice`
--

LOCK TABLES `invoice` WRITE;
/*!40000 ALTER TABLE `invoice` DISABLE KEYS */;
INSERT INTO `invoice` VALUES (1,2,1,1,1,1,'INV-00001','2026-10-31','ISSUED','EUR',144.00,31.68,175.68,NULL,'2026-10-31 21:25:25','2026-10-31 21:25:25'),(2,2,1,2,2,1,'INV-00002','2026-11-01','ISSUED','EUR',144.00,31.68,175.68,NULL,'2026-11-01 13:42:54','2026-11-01 13:42:54'),(3,2,3,3,3,1,'INV-00001','2026-11-13','ISSUED','EUR',153.00,33.66,186.66,NULL,'2026-11-13 20:17:16','2026-11-13 20:17:16');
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
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `invoice_line`
--

LOCK TABLES `invoice_line` WRITE;
/*!40000 ALTER TABLE `invoice_line` DISABLE KEYS */;
INSERT INTO `invoice_line` VALUES (1,2,1,1,1,1,'Radiatore di prova Gestiva V2',2.000,'BOX',80.00,10.00,22.00,31.68,144.00,1,9,'PZ',10.000000),(2,2,2,2,2,1,'Radiatore di prova Gestiva V2',2.000,'BOX',80.00,10.00,22.00,31.68,144.00,1,9,'PZ',10.000000),(3,2,3,3,3,1,'Radiatore di prova Gestiva V2',2.000,'PZ',85.00,10.00,22.00,33.66,153.00,1,1,'PZ',1.000000);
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
INSERT INTO `item` VALUES (1,2,'TEST-ART-001',NULL,'Radiatore di prova Gestiva V2','Radiatore di prova Gestiva V2','PRODUCT',1,'NONE',0,1,85.00,8.00,22.00,'2026-10-25 03:14:13','2026-10-26 18:48:17');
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
INSERT INTO `item_uom` VALUES (1,2,1,9,10.000000,1,1,NULL,1,'2026-10-25 21:43:02','2026-10-25 21:43:02');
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
) ENGINE=InnoDB AUTO_INCREMENT=23 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `journal_entry`
--

LOCK TABLES `journal_entry` WRITE;
/*!40000 ALTER TABLE `journal_entry` DISABLE KEYS */;
INSERT INTO `journal_entry` (`id`, `tenant_id`, `company_id`, `entry_number`, `entry_date`, `causal_code`, `description`, `reference_type`, `reference_id`, `currency_code`, `total_debit`, `total_credit`, `posted`, `notes`, `created_at`, `updated_at`) VALUES (1,2,1,'JE-00001','2026-10-31','PURCHASE_INVOICE','Fattura fornitore SI-00001','SUPPLIER_INVOICE',2,'EUR',175.68,175.68,_binary '','Fattura fornitore generata da ricezione merci GR-00001','2026-10-31 18:08:30','2026-10-31 18:08:30'),(2,2,1,'JE-00002','2026-10-31','PURCHASE_INVOICE','Fattura fornitore SI-00002','SUPPLIER_INVOICE',3,'EUR',175.68,175.68,_binary '','Fattura fornitore generata da ricezione merci GR-00002','2026-10-31 19:24:14','2026-10-31 19:24:14'),(3,2,1,'JE-00003','2026-10-31','SALES_INVOICE','Fattura cliente INV-00001','CUSTOMER_INVOICE',1,'EUR',175.68,175.68,_binary '',NULL,'2026-10-31 22:25:25','2026-10-31 22:25:25'),(4,2,1,'JE-00004','2026-11-01','SALES_INVOICE','Fattura cliente INV-00002','CUSTOMER_INVOICE',2,'EUR',175.68,175.68,_binary '',NULL,'2026-11-01 14:42:54','2026-11-01 14:42:54'),(5,2,3,'JE-00001','2026-11-06','PURCHASE_INVOICE','Fattura fornitore SI-00001','SUPPLIER_INVOICE',35,'EUR',63.24,63.24,_binary '',NULL,'2026-11-06 12:44:47','2026-11-06 12:44:47'),(6,2,3,'JE-00002','2026-11-06','PURCHASE_INVOICE','Fattura fornitore SI-00002','SUPPLIER_INVOICE',36,'EUR',55.34,55.34,_binary '',NULL,'2026-11-06 12:48:51','2026-11-06 12:48:51'),(7,2,3,'JE-00003','2026-11-06','PURCHASE_INVOICE','Fattura fornitore SI-00003','SUPPLIER_INVOICE',37,'EUR',39.53,39.53,_binary '',NULL,'2026-11-06 12:49:05','2026-11-06 12:49:05'),(9,2,3,'JE-00004','2026-11-06','SUPPLIER_PAYMENT','Pagamento scadenza SI-00001 - Rif. TEST-V2-SI00001-PARZ1','PAYMENT_DUE',5,'EUR',20.00,20.00,_binary '','','2026-11-06 15:03:59','2026-11-06 15:03:59'),(10,2,3,'JE-00005','2026-11-06','SUPPLIER_PAYMENT','Pagamento scadenza SI-00001 - Rif. TEST-V2-SI00001-SALDO','PAYMENT_DUE',5,'EUR',43.24,43.24,_binary '','Collaudo saldo definitivo fattura SI-00001','2026-11-06 15:13:24','2026-11-06 15:13:24'),(11,2,3,'JE-00006','2026-11-07','SUPPLIER_PAYMENT','Pagamento scadenza SI-00002 - Rif. TEST-V2-SI00002-SALDO','PAYMENT_DUE',6,'EUR',55.34,55.34,_binary '','','2026-11-07 02:44:23','2026-11-07 02:44:23'),(12,2,3,'JE-00007','2026-11-07','SUPPLIER_PAYMENT','Pagamento scadenza SI-00003 - Rif. TEST-V2-SI00003-SALDO','PAYMENT_DUE',7,'EUR',39.53,39.53,_binary '','','2026-11-07 02:45:42','2026-11-07 02:45:42'),(13,2,3,'JE-00008','2026-11-10','SUPPLIER_CREDIT_NOTE','Nota di credito fornitore SCN-00001','SUPPLIER_CREDIT_NOTE',1,'EUR',63.24,63.24,_binary '','Collaudo V9 - storno completo fattura SI-00001','2026-11-10 00:08:53','2026-11-10 00:08:53'),(14,2,3,'JE-00009','2026-11-10','SUPPLIER_CREDIT_NOTE','Nota di credito fornitore SCN-00002','SUPPLIER_CREDIT_NOTE',2,'EUR',23.72,23.72,_binary '','Collaudo V9 - storno parziale 0,300 BOX fattura SI-00002','2026-11-10 00:41:09','2026-11-10 00:41:09'),(15,2,3,'JE-00010','2026-11-10','SUPPLIER_CREDIT_NOTE','Nota di credito fornitore SCN-00004','SUPPLIER_CREDIT_NOTE',4,'EUR',31.62,31.62,_binary '','Collaudo V9 - storno residuo esatto 0,400 BOX SI-00002.','2026-11-10 02:08:10','2026-11-10 02:08:10'),(16,2,3,'JE-00011','2026-11-12','PURCHASE_INVOICE','Fattura fornitore SI-00004','SUPPLIER_INVOICE',38,'EUR',79.06,79.06,_binary '','Fattura fornitore generata da ricezione merci GR-00005','2026-11-12 00:21:04','2026-11-12 00:21:04'),(17,2,3,'JE-00012','2026-11-13','SALES_INVOICE','Fattura cliente INV-00001','CUSTOMER_INVOICE',3,'EUR',186.66,186.66,_binary '',NULL,'2026-11-13 21:17:16','2026-11-13 21:17:16'),(18,2,3,'JE-00013','2026-11-13','CUSTOMER_CREDIT_NOTE','Nota di credito cliente CCN-00002','CUSTOMER_CREDIT_NOTE',6,'EUR',93.33,93.33,_binary '','Rettifica parziale 1 PZ - verifica calcolo IVA corretto - Gestiva V2','2026-11-13 22:19:54','2026-11-13 22:19:54'),(19,2,3,'JE-00014','2026-11-14','CUSTOMER_RECEIPT','Incasso scadenza INV-00001 - Rif. TEST-V11-OVERPAY-001','PAYMENT_DUE',9,'EUR',100.00,100.00,_binary '','Collaudo V11 - incasso parziale dopo compensazione CCN-00002','2026-11-14 19:59:09','2026-11-14 19:59:09'),(20,2,3,'JE-00015','2026-11-14','SUPPLIER_PAYMENT','Pagamento scadenza SI-00004 - Rif. TEST-V10-PAYMENT-SALDO-001','PAYMENT_DUE',8,'EUR',69.06,69.06,_binary '','Collaudo V10 - pagamento a saldo dopo compensazione di 10,00 EUR','2026-11-14 20:36:31','2026-11-14 20:36:31'),(21,2,3,'JE-00016','2026-11-20','PURCHASE_INVOICE','Fattura fornitore SI-00005','SUPPLIER_INVOICE',39,'EUR',8.78,8.78,_binary '','Fattura fornitore generata da ricezione merci GR-00006','2026-11-20 15:05:35','2026-11-20 15:05:35'),(22,2,3,'JE-00017','2026-11-20','SUPPLIER_PAYMENT','Pagamento scadenza SI-00005 - Rif. TEST-SI-00005','PAYMENT_DUE',10,'EUR',8.78,8.78,_binary '','Collaudo pagamento fornitore Gestiva V2','2026-11-20 15:26:07','2026-11-20 15:26:07');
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
) ENGINE=InnoDB AUTO_INCREMENT=57 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `journal_entry_line`
--

LOCK TABLES `journal_entry_line` WRITE;
/*!40000 ALTER TABLE `journal_entry_line` DISABLE KEYS */;
INSERT INTO `journal_entry_line` VALUES (1,2,1,1,1,207,'Rilevazione costo acquisto',144.00,0.00,'2026-10-31 18:08:31','2026-10-31 18:08:31'),(2,2,1,1,2,202,'IVA a credito',31.68,0.00,'2026-10-31 18:08:31','2026-10-31 18:08:31'),(3,2,1,1,3,199,'Rilevazione debito fornitore',0.00,175.68,'2026-10-31 18:08:31','2026-10-31 18:08:31'),(4,2,1,2,1,207,'Rilevazione costo acquisto',144.00,0.00,'2026-10-31 19:24:14','2026-10-31 19:24:14'),(5,2,1,2,2,202,'IVA a credito',31.68,0.00,'2026-10-31 19:24:14','2026-10-31 19:24:14'),(6,2,1,2,3,199,'Rilevazione debito fornitore',0.00,175.68,'2026-10-31 19:24:14','2026-10-31 19:24:14'),(7,2,1,3,1,196,'Rilevazione credito cliente',175.68,0.00,'2026-10-31 22:25:25','2026-10-31 22:25:25'),(8,2,1,3,2,205,'Ricavi da vendite',0.00,144.00,'2026-10-31 22:25:25','2026-10-31 22:25:25'),(9,2,1,3,3,201,'IVA a debito',0.00,31.68,'2026-10-31 22:25:25','2026-10-31 22:25:25'),(10,2,1,4,1,196,'Rilevazione credito cliente',175.68,0.00,'2026-11-01 14:42:54','2026-11-01 14:42:54'),(11,2,1,4,2,205,'Ricavi da vendite',0.00,144.00,'2026-11-01 14:42:54','2026-11-01 14:42:54'),(12,2,1,4,3,201,'IVA a debito',0.00,31.68,'2026-11-01 14:42:54','2026-11-01 14:42:54'),(13,2,3,5,1,226,'Rilevazione costo acquisto',51.84,0.00,'2026-11-06 12:44:47','2026-11-06 12:44:47'),(14,2,3,5,2,221,'IVA a credito',11.40,0.00,'2026-11-06 12:44:47','2026-11-06 12:44:47'),(15,2,3,5,3,218,'Rilevazione debito fornitore',0.00,63.24,'2026-11-06 12:44:47','2026-11-06 12:44:47'),(16,2,3,6,1,226,'Rilevazione costo acquisto',45.36,0.00,'2026-11-06 12:48:51','2026-11-06 12:48:51'),(17,2,3,6,2,221,'IVA a credito',9.98,0.00,'2026-11-06 12:48:51','2026-11-06 12:48:51'),(18,2,3,6,3,218,'Rilevazione debito fornitore',0.00,55.34,'2026-11-06 12:48:51','2026-11-06 12:48:51'),(19,2,3,7,1,226,'Rilevazione costo acquisto',32.40,0.00,'2026-11-06 12:49:05','2026-11-06 12:49:05'),(20,2,3,7,2,221,'IVA a credito',7.13,0.00,'2026-11-06 12:49:05','2026-11-06 12:49:05'),(21,2,3,7,3,218,'Rilevazione debito fornitore',0.00,39.53,'2026-11-06 12:49:05','2026-11-06 12:49:05'),(22,2,3,9,1,218,'Pagamento scadenza SI-00001 - Rif. TEST-V2-SI00001-PARZ1',20.00,0.00,'2026-11-06 15:03:59','2026-11-06 15:03:59'),(23,2,3,9,2,213,'Pagamento scadenza SI-00001 - Rif. TEST-V2-SI00001-PARZ1',0.00,20.00,'2026-11-06 15:03:59','2026-11-06 15:03:59'),(24,2,3,10,1,218,'Pagamento scadenza SI-00001 - Rif. TEST-V2-SI00001-SALDO',43.24,0.00,'2026-11-06 15:13:24','2026-11-06 15:13:24'),(25,2,3,10,2,213,'Pagamento scadenza SI-00001 - Rif. TEST-V2-SI00001-SALDO',0.00,43.24,'2026-11-06 15:13:24','2026-11-06 15:13:24'),(26,2,3,11,1,218,'Pagamento scadenza SI-00002 - Rif. TEST-V2-SI00002-SALDO',55.34,0.00,'2026-11-07 02:44:23','2026-11-07 02:44:23'),(27,2,3,11,2,213,'Pagamento scadenza SI-00002 - Rif. TEST-V2-SI00002-SALDO',0.00,55.34,'2026-11-07 02:44:23','2026-11-07 02:44:23'),(28,2,3,12,1,218,'Pagamento scadenza SI-00003 - Rif. TEST-V2-SI00003-SALDO',39.53,0.00,'2026-11-07 02:45:42','2026-11-07 02:45:42'),(29,2,3,12,2,213,'Pagamento scadenza SI-00003 - Rif. TEST-V2-SI00003-SALDO',0.00,39.53,'2026-11-07 02:45:42','2026-11-07 02:45:42'),(30,2,3,13,1,218,'Storno debito verso fornitore',63.24,0.00,'2026-11-10 00:08:53','2026-11-10 00:08:53'),(31,2,3,13,2,226,'Rettifica costi di acquisto',0.00,51.84,'2026-11-10 00:08:53','2026-11-10 00:08:53'),(32,2,3,13,3,221,'Rettifica IVA a credito',0.00,11.40,'2026-11-10 00:08:53','2026-11-10 00:08:53'),(33,2,3,14,1,218,'Storno debito verso fornitore',23.72,0.00,'2026-11-10 00:41:09','2026-11-10 00:41:09'),(34,2,3,14,2,226,'Rettifica costi di acquisto',0.00,19.44,'2026-11-10 00:41:09','2026-11-10 00:41:09'),(35,2,3,14,3,221,'Rettifica IVA a credito',0.00,4.28,'2026-11-10 00:41:09','2026-11-10 00:41:09'),(36,2,3,15,1,218,'Storno debito verso fornitore',31.62,0.00,'2026-11-10 02:08:10','2026-11-10 02:08:10'),(37,2,3,15,2,226,'Rettifica costi di acquisto',0.00,25.92,'2026-11-10 02:08:10','2026-11-10 02:08:10'),(38,2,3,15,3,221,'Rettifica IVA a credito',0.00,5.70,'2026-11-10 02:08:10','2026-11-10 02:08:10'),(39,2,3,16,1,226,'Rilevazione costo acquisto',64.80,0.00,'2026-11-12 00:21:04','2026-11-12 00:21:04'),(40,2,3,16,2,221,'IVA a credito',14.26,0.00,'2026-11-12 00:21:04','2026-11-12 00:21:04'),(41,2,3,16,3,218,'Rilevazione debito fornitore',0.00,79.06,'2026-11-12 00:21:04','2026-11-12 00:21:04'),(42,2,3,17,1,215,'Rilevazione credito cliente',186.66,0.00,'2026-11-13 21:17:16','2026-11-13 21:17:16'),(43,2,3,17,2,224,'Ricavi da vendite',0.00,153.00,'2026-11-13 21:17:16','2026-11-13 21:17:16'),(44,2,3,17,3,220,'IVA a debito',0.00,33.66,'2026-11-13 21:17:16','2026-11-13 21:17:16'),(45,2,3,18,1,224,'Rettifica ricavi da vendite',76.50,0.00,'2026-11-13 22:19:54','2026-11-13 22:19:54'),(46,2,3,18,2,220,'Rettifica IVA a debito',16.83,0.00,'2026-11-13 22:19:54','2026-11-13 22:19:54'),(47,2,3,18,3,215,'Riduzione crediti verso clienti',0.00,93.33,'2026-11-13 22:19:54','2026-11-13 22:19:54'),(48,2,3,19,1,213,'Incasso scadenza INV-00001 - Rif. TEST-V11-OVERPAY-001',100.00,0.00,'2026-11-14 19:59:09','2026-11-14 19:59:09'),(49,2,3,19,2,215,'Incasso scadenza INV-00001 - Rif. TEST-V11-OVERPAY-001',0.00,100.00,'2026-11-14 19:59:09','2026-11-14 19:59:09'),(50,2,3,20,1,218,'Pagamento scadenza SI-00004 - Rif. TEST-V10-PAYMENT-SALDO-001',69.06,0.00,'2026-11-14 20:36:31','2026-11-14 20:36:31'),(51,2,3,20,2,212,'Pagamento scadenza SI-00004 - Rif. TEST-V10-PAYMENT-SALDO-001',0.00,69.06,'2026-11-14 20:36:31','2026-11-14 20:36:31'),(52,2,3,21,1,226,'Rilevazione costo acquisto',7.20,0.00,'2026-11-20 15:05:35','2026-11-20 15:05:35'),(53,2,3,21,2,221,'IVA a credito',1.58,0.00,'2026-11-20 15:05:35','2026-11-20 15:05:35'),(54,2,3,21,3,218,'Rilevazione debito fornitore',0.00,8.78,'2026-11-20 15:05:35','2026-11-20 15:05:35'),(55,2,3,22,1,218,'Pagamento scadenza SI-00005 - Rif. TEST-SI-00005',8.78,0.00,'2026-11-20 15:26:07','2026-11-20 15:26:07'),(56,2,3,22,2,213,'Pagamento scadenza SI-00005 - Rif. TEST-SI-00005',0.00,8.78,'2026-11-20 15:26:07','2026-11-20 15:26:07');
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
) ENGINE=InnoDB AUTO_INCREMENT=11 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `payment_due`
--

LOCK TABLES `payment_due` WRITE;
/*!40000 ALTER TABLE `payment_due` DISABLE KEYS */;
INSERT INTO `payment_due` VALUES (1,2,1,'PAYABLE','SUPPLIER',1,'SI-00001','2026-10-31','2026-11-30','SUPPLIER_INVOICE',2,'EUR',175.68,0.00,0.00,175.68,'OPEN','Scadenza generata da fattura fornitore','2026-10-31 18:08:31','2026-10-31 18:08:31'),(2,2,1,'PAYABLE','SUPPLIER',1,'SI-00002','2026-10-31','2026-11-30','SUPPLIER_INVOICE',3,'EUR',175.68,0.00,0.00,175.68,'OPEN','Scadenza generata da fattura fornitore','2026-10-31 19:24:14','2026-10-31 19:24:14'),(3,2,1,'RECEIVABLE','CUSTOMER',1,'INV-00001','2026-10-31','2026-11-30','CUSTOMER_INVOICE',1,'EUR',175.68,0.00,0.00,175.68,'OPEN','Scadenza generata da fattura cliente','2026-10-31 22:25:25','2026-10-31 22:25:25'),(4,2,1,'RECEIVABLE','CUSTOMER',1,'INV-00002','2026-11-01','2026-12-01','CUSTOMER_INVOICE',2,'EUR',175.68,0.00,0.00,175.68,'OPEN','Scadenza generata da fattura cliente','2026-11-01 14:42:54','2026-11-01 14:42:54'),(5,2,3,'PAYABLE','SUPPLIER',1,'SI-00001','2026-11-06','2026-12-06','SUPPLIER_INVOICE',35,'EUR',63.24,63.24,0.00,0.00,'PAID','Scadenza generata da fattura fornitore','2026-11-06 12:44:47','2026-11-06 15:13:24'),(6,2,3,'PAYABLE','SUPPLIER',1,'SI-00002','2026-11-06','2026-12-06','SUPPLIER_INVOICE',36,'EUR',55.34,55.34,0.00,0.00,'PAID','Scadenza generata da fattura fornitore','2026-11-06 12:48:51','2026-11-07 02:44:23'),(7,2,3,'PAYABLE','SUPPLIER',1,'SI-00003','2026-11-06','2026-12-06','SUPPLIER_INVOICE',37,'EUR',39.53,39.53,0.00,0.00,'PAID','Scadenza generata da fattura fornitore','2026-11-06 12:49:05','2026-11-07 02:45:42'),(8,2,3,'PAYABLE','SUPPLIER',1,'SI-00004','2026-11-12','2026-12-12','SUPPLIER_INVOICE',38,'EUR',79.06,69.06,10.00,0.00,'PAID','Scadenza generata da fattura fornitore','2026-11-12 00:21:04','2026-11-14 20:36:31'),(9,2,3,'RECEIVABLE','CUSTOMER',1,'INV-00001','2026-11-13','2026-12-13','CUSTOMER_INVOICE',3,'EUR',186.66,100.00,20.00,66.66,'PARTIALLY_PAID','Scadenza generata da fattura cliente','2026-11-13 21:17:16','2026-11-14 19:59:09'),(10,2,3,'PAYABLE','SUPPLIER',1,'SI-00005','2026-11-20','2026-12-20','SUPPLIER_INVOICE',39,'EUR',8.78,8.78,0.00,0.00,'PAID','Scadenza generata da fattura fornitore','2026-11-20 15:05:35','2026-11-20 15:26:07');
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
) ENGINE=InnoDB AUTO_INCREMENT=9 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `payment_transaction`
--

LOCK TABLES `payment_transaction` WRITE;
/*!40000 ALTER TABLE `payment_transaction` DISABLE KEYS */;
INSERT INTO `payment_transaction` VALUES (2,2,3,'OUT','SUPPLIER',1,5,'SUPPLIER_INVOICE',35,'2026-11-06',20.00,'Bonifico','TEST-V2-SI00001-PARZ1','','2026-11-06 15:03:59','2026-11-06 15:03:59',9),(3,2,3,'OUT','SUPPLIER',1,5,'SUPPLIER_INVOICE',35,'2026-11-06',43.24,'Bonifico','TEST-V2-SI00001-SALDO','Collaudo saldo definitivo fattura SI-00001','2026-11-06 15:13:24','2026-11-06 15:13:24',10),(4,2,3,'OUT','SUPPLIER',1,6,'SUPPLIER_INVOICE',36,'2026-11-07',55.34,'Bonifico','TEST-V2-SI00002-SALDO','','2026-11-07 02:44:23','2026-11-07 02:44:23',11),(5,2,3,'OUT','SUPPLIER',1,7,'SUPPLIER_INVOICE',37,'2026-11-07',39.53,'Bonifico','TEST-V2-SI00003-SALDO','','2026-11-07 02:45:42','2026-11-07 02:45:42',12),(6,2,3,'IN','CUSTOMER',1,9,'CUSTOMER_INVOICE',3,'2026-11-14',100.00,'Bonifico','TEST-V11-OVERPAY-001','Collaudo V11 - incasso parziale dopo compensazione CCN-00002','2026-11-14 19:59:09','2026-11-14 19:59:09',19),(7,2,3,'OUT','SUPPLIER',1,8,'SUPPLIER_INVOICE',38,'2026-11-14',69.06,'Bonifico','TEST-V10-PAYMENT-SALDO-001','Collaudo V10 - pagamento a saldo dopo compensazione di 10,00 EUR','2026-11-14 20:36:31','2026-11-14 20:36:31',20),(8,2,3,'OUT','SUPPLIER',1,10,'SUPPLIER_INVOICE',39,'2026-11-20',8.78,'Bonifico','TEST-SI-00005','Collaudo pagamento fornitore Gestiva V2','2026-11-20 15:26:07','2026-11-20 15:26:07',22);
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
INSERT INTO `persistent_logins` VALUES ('azienda-demo|malbasini@gmail.com','7AzpV7Yy7HQHGDjBYbHayg==','kdNWnrq2iblBpXoDNeXGoA==','2026-11-09 23:55:11'),('azienda-demo|collaudo.multicompany1783@example.invalid','9nPBqRoGPVNRMTZLP8tnaA==','qMBkADdaEGi9BjU6ZZbaKQ==','2026-11-04 00:37:54'),('azienda-demo|malbasini@gmail.com','dZ/NwKByRQaRox0Wi7npbQ==','mVyU2KHz6ERCv6XwB0lWBw==','2026-11-21 16:26:05'),('azienda-demo|malbasini@gmail.com','fUOikwOChMrhviWDvMa1JQ==','gz3d9B36yd+AK6mlMYg10w==','2026-11-25 19:04:07'),('azienda-demo|malbasini@gmail.com','gmPIl9H9KuGxZJQpxU7g6A==','Z6AJFbTaaNgxoztXulxgDg==','2026-11-10 02:02:18'),('azienda-demo|malbasini@gmail.com','MPBYGYrDkkA6oexHYlZESA==','JpJopDfQzkyPPLhlciVFfA==','2026-11-11 23:59:45'),('azienda-demo|malbasini@gmail.com','tv0qB6tEpvC/c2D3zOW0TQ==','NBRFaOJcfwsal7qOtegoXQ==','2026-11-19 16:54:38'),('azienda-demo|malbasini@gmail.com','xw0tVrNaKzXVKf71wdgJuw==','YbudF5sH1IEwaw5YkeaUMQ==','2026-11-26 22:28:50'),('azienda-demo|malbasini@gmail.com','ZWMrmd1C2ofwCMD1KaBVQg==','Ro/h7yc+T6s5ITTRJNvOmg==','2026-11-07 02:40:58');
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
) ENGINE=InnoDB AUTO_INCREMENT=38 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `purchase_order`
--

LOCK TABLES `purchase_order` WRITE;
/*!40000 ALTER TABLE `purchase_order` DISABLE KEYS */;
INSERT INTO `purchase_order` VALUES (1,2,1,'PO-00001','2026-10-25','2026-11-01',1,'DRAFT','EUR','TEST GESTIVA V2 - Primo ordine di acquisto per verifica ciclo passivo.',850.00,187.00,1037.00,'2026-10-25 03:34:36','2026-10-25 03:34:36'),(2,2,1,'PO-00002','2026-10-27','2026-11-03',1,'CONFIRMED','EUR','',144.00,31.68,175.68,'2026-10-27 21:23:25','2026-10-27 21:30:53'),(3,2,1,'PO-00003','2026-10-31','2026-11-07',1,'CONFIRMED','EUR','',144.00,31.68,175.68,'2026-10-31 19:06:22','2026-10-31 19:08:15'),(33,2,3,'PO-00001','2026-11-06','2026-11-13',1,'CONFIRMED','EUR','Collaudo ricevimenti parziali Gestiva V2',129.60,28.51,158.11,'2026-11-06 01:54:28','2026-11-06 01:58:35'),(34,2,3,'PO-00002','2026-11-06','2026-11-13',1,'CONFIRMED','EUR','',129.60,28.51,158.11,'2026-11-06 03:15:05','2026-11-06 03:15:18'),(35,2,3,'PO-00003','2026-11-12','2026-11-19',1,'CONFIRMED','EUR','Collaudo ciclo passivo e compensazioni V10',64.80,14.26,79.06,'2026-11-12 00:14:59','2026-11-12 00:14:59'),(36,2,3,'PO-00004','2026-11-18','2026-11-25',1,'CONFIRMED','EUR','',7.20,1.58,8.78,'2026-11-18 17:16:14','2026-11-18 17:16:14'),(37,2,3,'PO-00005','2026-11-21','2026-11-28',1,'CONFIRMED','EUR','Collaudo interfaccia ubicazioni ricevimento merci',72.00,15.84,87.84,'2026-11-21 04:51:23','2026-11-21 04:51:23');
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
) ENGINE=InnoDB AUTO_INCREMENT=38 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `purchase_order_line`
--

LOCK TABLES `purchase_order_line` WRITE;
/*!40000 ALTER TABLE `purchase_order_line` DISABLE KEYS */;
INSERT INTO `purchase_order_line` VALUES (1,2,1,1,1,NULL,NULL,'Radiatore di prova Gestiva V2',10.000,85.00,0.00,22.00,850.00,187.00,1037.00,'2026-10-25 03:34:36','2026-10-25 03:34:36'),(2,2,2,1,1,9,10.000000,'Radiatore di prova Gestiva V2',2.000,80.00,10.00,22.00,144.00,31.68,175.68,'2026-10-27 21:23:25','2026-10-27 21:23:25'),(3,2,3,1,1,9,10.000000,'Radiatore di prova Gestiva V2',2.000,80.00,10.00,22.00,144.00,31.68,175.68,'2026-10-31 19:06:22','2026-10-31 19:06:22'),(33,2,33,1,1,9,10.000000,'Radiatore di prova Gestiva V2',2.000,72.00,10.00,22.00,129.60,28.51,158.11,'2026-11-06 01:54:28','2026-11-06 01:54:28'),(34,2,34,1,1,9,10.000000,'Radiatore di prova Gestiva V2',2.000,72.00,10.00,22.00,129.60,28.51,158.11,'2026-11-06 03:15:05','2026-11-06 03:15:05'),(35,2,35,1,1,9,10.000000,'Radiatore di prova Gestiva V2',1.000,72.00,10.00,22.00,64.80,14.26,79.06,'2026-11-12 00:14:59','2026-11-12 00:14:59'),(36,2,36,1,1,1,1.000000,'Radiatore di prova Gestiva V2',1.000,8.00,10.00,22.00,7.20,1.58,8.78,'2026-11-18 17:16:15','2026-11-18 17:16:15'),(37,2,37,1,1,1,1.000000,'Radiatore di prova Gestiva V2',10.000,7.20,0.00,22.00,72.00,15.84,87.84,'2026-11-21 04:51:23','2026-11-21 04:51:23');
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
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `quote`
--

LOCK TABLES `quote` WRITE;
/*!40000 ALTER TABLE `quote` DISABLE KEYS */;
INSERT INTO `quote` VALUES (1,2,1,'QUO-00001','2026-10-31','2026-11-30','ACCEPTED','EUR',144.00,31.68,175.68,'','2026-10-31 22:27:47','2026-10-31 23:02:50',1),(2,2,1,'QUO-00002','2026-11-01','2026-12-01','ACCEPTED','EUR',144.00,31.68,175.68,'','2026-11-01 14:17:34','2026-11-01 14:52:28',1),(3,2,1,'QUO-00001','2026-11-13','2026-12-13','ACCEPTED','EUR',153.00,33.66,186.66,'','2026-11-13 20:53:03','2026-11-13 21:41:39',3),(4,2,1,'QUO-00002','2026-11-21','2026-12-21','ACCEPTED','EUR',85.00,18.70,103.70,'','2026-11-21 05:27:17','2026-11-21 05:27:17',3);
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
) ENGINE=InnoDB AUTO_INCREMENT=9 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `quote_line`
--

LOCK TABLES `quote_line` WRITE;
/*!40000 ALTER TABLE `quote_line` DISABLE KEYS */;
INSERT INTO `quote_line` VALUES (2,2,1,1,1,'Radiatore di prova Gestiva V2',2.000,'BOX',80.00,10.00,22.00,144.00,'2026-10-31 23:02:45','2026-10-31 23:02:45',NULL,NULL,NULL,1,9,'PZ',10.000000),(4,2,1,2,1,'Radiatore di prova Gestiva V2',2.000,'BOX',80.00,10.00,22.00,144.00,'2026-11-01 14:52:16','2026-11-01 14:52:16',NULL,NULL,NULL,1,9,'PZ',10.000000),(6,2,3,3,1,'Radiatore di prova Gestiva V2',2.000,'PZ',85.00,10.00,22.00,153.00,'2026-11-13 21:41:39','2026-11-13 21:41:39',NULL,NULL,NULL,1,1,'PZ',1.000000),(8,2,3,4,1,'Radiatore di prova Gestiva V2',1.000,'PZ',85.00,0.00,22.00,85.00,'2026-11-21 05:27:17','2026-11-21 05:27:17',NULL,NULL,NULL,1,1,'PZ',1.000000);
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
) ENGINE=InnoDB AUTO_INCREMENT=30 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `role`
--

LOCK TABLES `role` WRITE;
/*!40000 ALTER TABLE `role` DISABLE KEYS */;
INSERT INTO `role` VALUES (15,'2026-06-05 21:48:00.664185','2026-06-05 21:48:00.664188',0,'ROLE_WAREHOUSE','ROLE_WAREHOUSE',_binary ''),(16,'2026-06-05 21:48:00.664185','2026-06-05 21:48:00.664185',0,'ROLE_SALES','ROLE_SALES',_binary ''),(17,'2026-06-05 21:48:00.664185','2026-06-05 21:48:00.664185',0,'ROLE_PURCHASING','ROLE_PURCHASING',_binary ''),(18,'2026-06-05 21:48:00.664185','2026-06-05 21:48:00.664185',0,'ROLE_ACCOUNTING','ROLE_ACCOUNTING',_binary ''),(20,'2026-10-08 01:14:37.572569','2026-10-08 01:14:37.572573',2,'ROLE_ADMIN','Amministratore',_binary ''),(26,'2026-11-04 00:56:13.873673','2026-11-04 00:56:13.873684',2,'ROLE_WAREHOUSE','Magazzino',_binary ''),(27,'2026-11-04 00:56:13.890723','2026-11-04 00:56:13.890731',2,'ROLE_ACCOUNTING','Contabilità',_binary ''),(28,'2026-11-04 00:56:13.891734','2026-11-04 00:56:13.891739',2,'ROLE_SALES','Vendite',_binary ''),(29,'2026-11-04 00:56:13.892489','2026-11-04 00:56:13.892494',2,'ROLE_PURCHASING','Acquisti',_binary '');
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
) ENGINE=InnoDB AUTO_INCREMENT=13 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sales_order`
--

LOCK TABLES `sales_order` WRITE;
/*!40000 ALTER TABLE `sales_order` DISABLE KEYS */;
INSERT INTO `sales_order` VALUES (1,2,1,1,1,'SO-00001','2026-10-31','FULFILLED','EUR',175.68,'2026-10-31 23:02:50','2026-10-31 23:07:17',144.00,31.68),(2,2,1,1,2,'SO-00002','2026-11-01','FULFILLED','EUR',175.68,'2026-11-01 14:52:28','2026-11-01 15:24:30',144.00,31.68),(3,2,3,1,3,'SO-00001','2026-11-13','FULFILLED','EUR',186.66,'2026-11-13 21:43:10','2026-11-13 21:55:09',153.00,33.66),(12,2,3,1,4,'SO-00002','2026-11-21','FULFILLED','EUR',103.70,'2026-11-21 05:28:49','2026-11-21 05:30:33',85.00,18.70);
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
) ENGINE=InnoDB AUTO_INCREMENT=13 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sales_order_line`
--

LOCK TABLES `sales_order_line` WRITE;
/*!40000 ALTER TABLE `sales_order_line` DISABLE KEYS */;
INSERT INTO `sales_order_line` VALUES (1,2,1,1,1,'Radiatore di prova Gestiva V2',2.000,'BOX',80.00,144.00,'2026-10-31 23:02:50','2026-10-31 23:02:50',10.00,22.00,31.68,1,9,'PZ',10.000000),(2,2,1,2,1,'Radiatore di prova Gestiva V2',2.000,'BOX',80.00,144.00,'2026-11-01 14:52:28','2026-11-01 14:52:28',10.00,22.00,31.68,1,9,'PZ',10.000000),(3,2,3,3,1,'Radiatore di prova Gestiva V2',2.000,'PZ',85.00,153.00,'2026-11-13 21:43:10','2026-11-13 21:43:10',10.00,22.00,33.66,1,1,'PZ',1.000000),(12,2,3,12,1,'Radiatore di prova Gestiva V2',1.000,'PZ',85.00,85.00,'2026-11-21 05:28:49','2026-11-21 05:28:49',0.00,22.00,18.70,1,1,'PZ',1.000000);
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
INSERT INTO `supplier` VALUES (1,2,'TEST-FOR-001','Fornitore Demo Gestiva',NULL,NULL,'test@example.com',NULL,'Via Test 1','Roma','00100','RM','IT',NULL,1,'2026-10-25 03:08:08','2026-10-25 03:08:08');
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
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `supplier_credit_note_compensation`
--

LOCK TABLES `supplier_credit_note_compensation` WRITE;
/*!40000 ALTER TABLE `supplier_credit_note_compensation` DISABLE KEYS */;
INSERT INTO `supplier_credit_note_compensation` VALUES (1,2,3,2,8,'4a685b61-5282-4caf-be90-57ec8b5dc3c9','2026-11-12',10.00,'Collaudo Gestiva V10 - compensazione parziale','2026-11-12 00:31:10','2026-11-12 00:31:10');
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
) ENGINE=InnoDB AUTO_INCREMENT=40 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `supplier_invoice`
--

LOCK TABLES `supplier_invoice` WRITE;
/*!40000 ALTER TABLE `supplier_invoice` DISABLE KEYS */;
INSERT INTO `supplier_invoice` VALUES (2,2,1,'SI-00001','2026-10-31',1,1,2,'REGISTERED','EUR','Fattura fornitore generata da ricezione merci GR-00001',144.00,31.68,175.68,'2026-10-31 18:03:41','2026-10-31 18:08:30'),(3,2,1,'SI-00002','2026-10-31',1,2,3,'REGISTERED','EUR','Fattura fornitore generata da ricezione merci GR-00002',144.00,31.68,175.68,'2026-10-31 19:12:04','2026-10-31 19:24:14'),(35,2,3,'SI-00001','2026-11-06',1,55,34,'REGISTERED','EUR',NULL,51.84,11.40,63.24,'2026-11-06 12:37:29','2026-11-06 12:44:47'),(36,2,3,'SI-00002','2026-11-06',1,56,34,'REGISTERED','EUR',NULL,45.36,9.98,55.34,'2026-11-06 12:40:16','2026-11-06 12:48:51'),(37,2,3,'SI-00003','2026-11-06',1,57,34,'REGISTERED','EUR',NULL,32.40,7.13,39.53,'2026-11-06 12:41:13','2026-11-06 12:49:05'),(38,2,3,'SI-00004','2026-11-12',1,58,35,'REGISTERED','EUR','Fattura fornitore generata da ricezione merci GR-00005',64.80,14.26,79.06,'2026-11-12 00:18:40','2026-11-12 00:21:04'),(39,2,3,'SI-00005','2026-11-20',1,59,36,'REGISTERED','EUR','Fattura fornitore generata da ricezione merci GR-00006',7.20,1.58,8.78,'2026-11-20 15:02:03','2026-11-20 15:05:35');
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
) ENGINE=InnoDB AUTO_INCREMENT=34 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `supplier_invoice_line`
--

LOCK TABLES `supplier_invoice_line` WRITE;
/*!40000 ALTER TABLE `supplier_invoice_line` DISABLE KEYS */;
INSERT INTO `supplier_invoice_line` VALUES (1,2,2,1,1,'Radiatore di prova Gestiva V2',2.000,80.00,10.00,22.00,144.00,31.68,175.68,'2026-10-31 18:03:41','2026-10-31 18:03:41',NULL,NULL,NULL,NULL),(2,2,3,1,1,'Radiatore di prova Gestiva V2',2.000,80.00,10.00,22.00,144.00,31.68,175.68,'2026-10-31 19:12:04','2026-10-31 19:12:04',9,'BOX','PZ',10.000000),(29,2,35,1,1,'Radiatore di prova Gestiva V2',0.800,72.00,10.00,22.00,51.84,11.40,63.24,'2026-11-06 12:37:29','2026-11-06 12:37:29',9,'BOX','PZ',10.000000),(30,2,36,1,1,'Radiatore di prova Gestiva V2',0.700,72.00,10.00,22.00,45.36,9.98,55.34,'2026-11-06 12:40:16','2026-11-06 12:40:16',9,'BOX','PZ',10.000000),(31,2,37,1,1,'Radiatore di prova Gestiva V2',0.500,72.00,10.00,22.00,32.40,7.13,39.53,'2026-11-06 12:41:13','2026-11-06 12:41:13',9,'BOX','PZ',10.000000),(32,2,38,1,1,'Radiatore di prova Gestiva V2',1.000,72.00,10.00,22.00,64.80,14.26,79.06,'2026-11-12 00:18:40','2026-11-12 00:18:40',9,'BOX','PZ',10.000000),(33,2,39,1,1,'Radiatore di prova Gestiva V2',1.000,8.00,10.00,22.00,7.20,1.58,8.78,'2026-11-20 15:02:03','2026-11-20 15:02:03',1,'PZ','PZ',1.000000);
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
INSERT INTO `tenant` VALUES (2,'Azienda Demo','azienda-demo','marco.albasini@pec.it','ACTIVE','it','EUR','2026-10-08 01:14:37','2026-10-08 01:14:37','FIFO',1,'ACTIVE','PROFESSIONAL');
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
) ENGINE=InnoDB AUTO_INCREMENT=10 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `unit_of_measure`
--

LOCK TABLES `unit_of_measure` WRITE;
/*!40000 ALTER TABLE `unit_of_measure` DISABLE KEYS */;
INSERT INTO `unit_of_measure` VALUES (1,2,'PZ','Pezzo','pz','UNIT',0,1,'2026-10-08 01:14:37','2026-10-08 01:14:37'),(2,2,'KG','Chilogrammo','kg','MASS',3,1,'2026-10-08 01:14:37','2026-10-08 01:14:37'),(3,2,'G','Grammo','g','MASS',3,1,'2026-10-08 01:14:37','2026-10-08 01:14:37'),(4,2,'L','Litro','l','VOLUME',3,1,'2026-10-08 01:14:37','2026-10-08 01:14:37'),(5,2,'ML','Millilitro','ml','VOLUME',3,1,'2026-10-08 01:14:37','2026-10-08 01:14:37'),(6,2,'M','Metro','m','LENGTH',3,1,'2026-10-08 01:14:37','2026-10-08 01:14:37'),(7,2,'M2','Metro quadrato','m²','AREA',3,1,'2026-10-08 01:14:37','2026-10-08 01:14:37'),(8,2,'H','Ora','h','TIME',2,1,'2026-10-08 01:14:37','2026-10-08 01:14:37'),(9,2,'BOX','Scatola','box','UNIT',0,1,'2026-10-25 20:44:09','2026-10-25 20:44:09');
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
) ENGINE=InnoDB AUTO_INCREMENT=29 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `user_company_access`
--

LOCK TABLES `user_company_access` WRITE;
/*!40000 ALTER TABLE `user_company_access` DISABLE KEYS */;
INSERT INTO `user_company_access` VALUES (4,2,10,1,'2026-11-04 01:01:59','2026-11-04 01:01:59'),(23,2,10,3,'2026-11-04 01:32:40','2026-11-04 01:32:40');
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
) ENGINE=InnoDB AUTO_INCREMENT=35 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `user_role`
--

LOCK TABLES `user_role` WRITE;
/*!40000 ALTER TABLE `user_role` DISABLE KEYS */;
INSERT INTO `user_role` VALUES (1,'2026-10-08 01:14:37.577688','2026-10-08 01:14:37.577694',2,20,1),(8,'2026-11-04 01:01:59.155587','2026-11-04 01:01:59.155598',2,28,10),(9,'2026-11-04 01:01:59.156887','2026-11-04 01:01:59.156892',2,26,10);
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
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `warehouse`
--

LOCK TABLES `warehouse` WRITE;
/*!40000 ALTER TABLE `warehouse` DISABLE KEYS */;
INSERT INTO `warehouse` VALUES (1,2,1,'MAG-TEST-001','Magazzino Test Gestiva V2','Magazzino dedicato ai collaudi Gestiva V2','PHYSICAL',0,1,NULL,NULL),(2,2,3,'MAG-TEST-001','Magazzino Test Gestiva V2','Magazzino dedicato ai collaudi Gestiva V2','PHYSICAL',0,1,NULL,NULL);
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
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `warehouse_location`
--

LOCK TABLES `warehouse_location` WRITE;
/*!40000 ALTER TABLE `warehouse_location` DISABLE KEYS */;
INSERT INTO `warehouse_location` VALUES (1,2,2,NULL,'U1-TEST-A01','Area A - Collaudo ubicazioni U1','STORAGE',NULL,1,'2026-11-15 23:44:41','2026-11-15 23:44:41'),(2,2,2,1,'U1-TEST-A01-01','Scaffale 01 - Area A - Aggiornato','STORAGE','LOC-U1-A01-01-REV1',1,'2026-11-15 23:49:17','2026-11-16 19:09:27'),(4,2,2,NULL,'U1-TEST-DEACT-01','Collaudo disattivazione U1','STORAGE',NULL,0,'2026-11-17 17:58:58','2026-11-17 17:59:36'),(5,2,2,NULL,'U1-TEST-RACE-01','Collaudo concorrenza movimenti e disattivazione','STORAGE',NULL,1,'2026-11-18 04:07:44','2026-11-18 04:07:44');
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

-- Dump completed on 2026-12-01 20:19:04
