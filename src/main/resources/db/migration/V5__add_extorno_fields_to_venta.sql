-- ==============================================================================
-- V5: Soporte de extorno / devolución total o parcial en ventas y detalleventa
-- ==============================================================================

ALTER TABLE `venta`
  ADD COLUMN `estado_venta` VARCHAR(30) DEFAULT 'COMPLETADA',
  ADD COLUMN `monto_extornado` DOUBLE DEFAULT 0,
  ADD COLUMN `motivo_extorno` VARCHAR(255) DEFAULT NULL,
  ADD COLUMN `fecha_extorno` DATETIME(6) DEFAULT NULL,
  ADD COLUMN `usuario_extorno` VARCHAR(100) DEFAULT NULL;

ALTER TABLE `detalleventa`
  ADD COLUMN `unidades_devueltas` INT DEFAULT 0;
