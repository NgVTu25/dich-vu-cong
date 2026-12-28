-- TBL-016: ghi thêm thao tác lưu nháp, kích hoạt, xóa nháp biểu mẫu. V15 dành cho giới hạn đăng nhập sai.
ALTER TABLE NHAT_KY_THAO_TAC DROP CONSTRAINT nhat_ky_thao_tac_thao_tac_check;
ALTER TABLE NHAT_KY_THAO_TAC ADD CONSTRAINT nhat_ky_thao_tac_thao_tac_check CHECK (THAO_TAC IN (
    'LOGIN_SUCCESS', 'LOGIN_FAILED', 'LOGIN_BLOCKED', 'PASSWORD_CHANGE', 'PROFILE_UPDATE',
    'ACCOUNT_APPROVE', 'ACCOUNT_REJECT', 'ACCOUNT_AUTO_REJECT',
    'APPLICATION_VIEW', 'ACCOUNT_VIEW', 'DOCUMENT_DOWNLOAD',
    'FORM_SAVE', 'FORM_ACTIVATE', 'FORM_DELETE'));
ALTER TABLE NHAT_KY_THAO_TAC DROP CONSTRAINT nhat_ky_thao_tac_loai_doi_tuong_check;
ALTER TABLE NHAT_KY_THAO_TAC ADD CONSTRAINT nhat_ky_thao_tac_loai_doi_tuong_check
    CHECK (LOAI_DOI_TUONG IN ('ACCOUNT', 'APPLICATION', 'FORM'));

-- TBL-008: số phiên bản lớn nhất đã xóa, để lần lưu sau không cấp lại.
ALTER TABLE THU_TUC ADD COLUMN PHIEN_BAN_DA_XOA INTEGER;
