-- ==============================================================================
-- V7: Campos para Dashboards Ejecutivos, Metodos de Pago, Creditos y SUNAT
-- ==============================================================================

ALTER TABLE `venta`
  ADD COLUMN `metodo_pago` VARCHAR(30) DEFAULT 'EFECTIVO',
  ADD COLUMN `condicion_pago` VARCHAR(20) DEFAULT 'CONTADO',
  ADD COLUMN `fecha_vencimiento_pago` DATETIME(6) DEFAULT NULL,
  ADD COLUMN `saldo_pendiente` DOUBLE DEFAULT 0,
  ADD COLUMN `estado_sunat` VARCHAR(25) DEFAULT 'ACEPTADO',
  ADD COLUMN `observacion_sunat` VARCHAR(255) DEFAULT NULL;

UPDATE `venta`
SET `metodo_pago` = 'EFECTIVO'
WHERE `metodo_pago` IS NULL;

UPDATE `venta`
SET `condicion_pago` = 'CONTADO',
    `saldo_pendiente` = 0
WHERE `condicion_pago` IS NULL;

UPDATE `venta`
SET `estado_sunat` = CASE
    WHEN `tipocomprobante_idtipocomprobante` IN (1, 2) THEN 'ACEPTADO'
    ELSE 'NO_APLICA'
END
WHERE `estado_sunat` IS NULL;

CREATE INDEX `idx_venta_fecha_estado` ON `venta` (`fechaventa`, `estado_venta`);
CREATE INDEX `idx_venta_credito_saldo` ON `venta` (`condicion_pago`, `saldo_pendiente`);
CREATE INDEX `idx_venta_estado_sunat` ON `venta` (`estado_sunat`, `tipocomprobante_idtipocomprobante`);
CREATE INDEX `idx_dc_producto_id` ON `detallecompra` (`producto_idproducto`, `iddetallecompra`);

CREATE TABLE IF NOT EXISTS `configuracion_meta` (
  `id` BIGINT NOT NULL PRIMARY KEY,
  `meta_diaria` DOUBLE NOT NULL DEFAULT 1500.0,
  `margen_minimo_alerta` DOUBLE NOT NULL DEFAULT 10.0,
  `dias_stockout_critico` INT NOT NULL DEFAULT 7,
  `dias_stockout_ambar` INT NOT NULL DEFAULT 10,
  `dias_stock_muerto` INT NOT NULL DEFAULT 90,
  `updated_at` DATETIME(6) DEFAULT CURRENT_TIMESTAMP(6)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO `configuracion_meta` (
  `id`, `meta_diaria`, `margen_minimo_alerta`, `dias_stockout_critico`, `dias_stockout_ambar`, `dias_stock_muerto`
)
VALUES (1, 1500.0, 10.0, 7, 10, 90)
ON DUPLICATE KEY UPDATE `id` = `id`;
