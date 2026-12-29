-- ==============================================================================
-- V6: Tablas de analítica de marketing (Zero-results), recomendaciones cruzadas
--     precalculadas, zonas de envío e índices de aceleración.
-- ==============================================================================

-- 1. Registro ligero de búsquedas en tienda (incluye Zero-Results para optimizar inventario)
CREATE TABLE IF NOT EXISTS `busqueda_log` (
  `idbusqueda` BIGINT NOT NULL AUTO_INCREMENT,
  `termino` VARCHAR(200) NOT NULL,
  `filtros_json` VARCHAR(500) DEFAULT NULL,
  `resultados_count` INT NOT NULL DEFAULT 0,
  `origen` VARCHAR(50) DEFAULT 'TIENDA_HOME',
  `fecha` DATETIME(6) NOT NULL,
  PRIMARY KEY (`idbusqueda`),
  KEY `idx_busqueda_fecha` (`fecha`),
  KEY `idx_busqueda_zero` (`resultados_count`, `termino`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 2. Tabla precalculada de recomendaciones cruzadas ("Otros también llevaron")
CREATE TABLE IF NOT EXISTS `producto_recomendacion` (
  `idrecomendacion` BIGINT NOT NULL AUTO_INCREMENT,
  `producto_id` BIGINT NOT NULL,
  `recomendado_id` BIGINT NOT NULL,
  `score` INT NOT NULL DEFAULT 1,
  `updated_at` DATETIME(6) NOT NULL,
  PRIMARY KEY (`idrecomendacion`),
  UNIQUE KEY `uk_prod_rec` (`producto_id`, `recomendado_id`),
  KEY `idx_rec_producto_score` (`producto_id`, `score` DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 3. Zonas de envío, tarifas y tiempos de entrega (código postal / ciudad)
CREATE TABLE IF NOT EXISTS `zona_envio` (
  `idzona` BIGINT NOT NULL AUTO_INCREMENT,
  `codigo_postal` VARCHAR(20) NOT NULL,
  `ciudad` VARCHAR(120) NOT NULL,
  `departamento` VARCHAR(100) NOT NULL,
  `tarifa` DOUBLE NOT NULL DEFAULT 0,
  `dias_min` INT NOT NULL DEFAULT 0,
  `dias_max` INT NOT NULL DEFAULT 1,
  `envio_gratis_desde` DOUBLE NOT NULL DEFAULT 150,
  `activo` TINYINT(1) NOT NULL DEFAULT 1,
  PRIMARY KEY (`idzona`),
  KEY `idx_zona_cp` (`codigo_postal`),
  KEY `idx_zona_ciudad` (`ciudad`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 4. Log de consultas de cobertura de envío (para KPI de abandono por zona)
CREATE TABLE IF NOT EXISTS `envio_consulta_log` (
  `idconsulta` BIGINT NOT NULL AUTO_INCREMENT,
  `termino_zona` VARCHAR(120) NOT NULL,
  `zona_id` BIGINT DEFAULT NULL,
  `subtotal_carrito` DOUBLE DEFAULT 0,
  `costo_envio_calculado` DOUBLE DEFAULT 0,
  `fecha` DATETIME(6) NOT NULL,
  PRIMARY KEY (`idconsulta`),
  KEY `idx_envio_consulta_fecha` (`fecha`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Semilla inicial de zonas de envío (solo si está vacía)
INSERT INTO `zona_envio` (`codigo_postal`, `ciudad`, `departamento`, `tarifa`, `dias_min`, `dias_max`, `envio_gratis_desde`, `activo`)
SELECT * FROM (
  SELECT '10655' AS cp, 'Baños (Centro y Alrededores)' AS ciudad, 'Huánuco' AS dep, 0.0 AS tarifa, 0 AS dmin, 0 AS dmax, 0.0 AS gratis, 1 AS act
  UNION ALL SELECT '10650', 'La Unión / Ripán / Pachas', 'Huánuco', 6.0, 0, 1, 100.0, 1
  UNION ALL SELECT '10001', 'Huánuco Ciudad (Amarilis / Pillco Marca)', 'Huánuco', 8.0, 1, 1, 150.0, 1
  UNION ALL SELECT '10101', 'Ambo', 'Huánuco', 10.0, 1, 2, 150.0, 1
  UNION ALL SELECT '10131', 'Tingo María', 'Huánuco', 14.0, 1, 2, 180.0, 1
  UNION ALL SELECT '15001', 'Lima Metropolitana y Callao', 'Lima', 18.0, 2, 4, 250.0, 1
  UNION ALL SELECT '00000', 'Otras Ciudades del Perú (Shalom / Olva)', 'Nacional', 20.0, 3, 6, 300.0, 1
) AS seed
WHERE NOT EXISTS (SELECT 1 FROM `zona_envio` LIMIT 1);

-- 5. Índices para acelerar co-ocurrencia en detalleventa y reportes
CREATE INDEX `idx_dv_venta_producto` ON `detalleventa` (`venta_idventa`, `producto_idproducto`);
CREATE INDEX `idx_dv_producto` ON `detalleventa` (`producto_idproducto`);
CREATE INDEX `idx_venta_fechaventa` ON `venta` (`fechaventa`);
