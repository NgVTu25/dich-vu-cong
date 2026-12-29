-- TBL-016: địa chỉ IP của người thực hiện (F-CM-007). Là dữ liệu cá nhân; dòng do job ghi thì để trống.
ALTER TABLE NHAT_KY_THAO_TAC ADD COLUMN DIA_CHI_IP VARCHAR(45);
