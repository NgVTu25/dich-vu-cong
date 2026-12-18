/* SCR-OFF-007 – Trang thông tin cá nhân & đổi mật khẩu (Cán bộ). */
"use client";

import { useRouter } from "next/navigation";
import { useEffect, useRef, useState } from "react";
import { useAuth } from "@/components/AuthProvider";
import { Alert, Button, Field, Notice } from "@/components/ui";
import { ApiError } from "@/lib/api";
import { msg } from "@/lib/messages";
import { changePassword, updateProfile } from "@/lib/profile";

const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const PHONE_RE = /^0[0-9]{9}$/;
const PASSWORD_RE = /^(?=.*[a-z])(?=.*[A-Z])(?=.*[0-9]).{8,72}$/;
const ROLE_LABEL: Record<string, string> = {
  OFFICER: "Cán bộ tiếp nhận & thẩm định",
  ADMIN: "Quản trị viên",
};

export function ProfileView() {
  const { user, loading, updateUser, logout } = useAuth();
  const router = useRouter();

  const [emailDraft, setEmailDraft] = useState<string | null>(null);
  const [phoneDraft, setPhoneDraft] = useState<string | null>(null);
  const [profileErrors, setProfileErrors] = useState<Record<string, string>>({});
  const [profileNotice, setProfileNotice] = useState<string | null>(null);
  const [profileAlert, setProfileAlert] = useState<string | null>(null);
  const [savingProfile, setSavingProfile] = useState(false);

  const [currentPassword, setCurrentPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [passwordErrors, setPasswordErrors] = useState<Record<string, string>>({});
  const [passwordAlert, setPasswordAlert] = useState<string | null>(null);
  const [savingPassword, setSavingPassword] = useState(false);
  const passwordChangedRef = useRef(false);

  useEffect(() => {
    if (!loading && !user && !passwordChangedRef.current) {
      router.replace("/dang-nhap");
    }
  }, [loading, user, router]);

  if (loading || !user) {
    return <p className="text-sm text-[#475569]">Đang tải...</p>;
  }

  const email = emailDraft ?? user.email ?? "";
  const phone = phoneDraft ?? user.phone ?? "";

  async function onSaveProfile(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();
    setProfileNotice(null);
    setProfileAlert(null);
    const trimmedEmail = email.trim().toLowerCase();
    const trimmedPhone = phone.trim();
    const errs: Record<string, string> = {};
    if (!trimmedEmail) errs.email = msg("MSG-E001", "Email");
    else if (trimmedEmail.length > 150) errs.email = msg("MSG-E007", "Email", 150);
    else if (!EMAIL_RE.test(trimmedEmail)) errs.email = msg("MSG-E002", "Email");

    if (!trimmedPhone) errs.phone = msg("MSG-E001", "Số điện thoại");
    else if (!PHONE_RE.test(trimmedPhone)) errs.phone = msg("MSG-E002", "Số điện thoại");

    setProfileErrors(errs);
    if (Object.keys(errs).length > 0) return;

    setSavingProfile(true);
    try {
      const updated = await updateProfile({ email: trimmedEmail, phone: trimmedPhone });
      updateUser(updated);
      setEmailDraft(null);
      setPhoneDraft(null);
      setProfileNotice(msg("MSG-I014"));
    } catch (err) {
      if (err instanceof ApiError && err.fields && Object.keys(err.fields).length > 0) {
        setProfileErrors(err.fields);
      } else {
        setProfileAlert(err instanceof ApiError ? err.message : msg("MSG-E999"));
      }
    } finally {
      setSavingProfile(false);
    }
  }

  async function onChangePassword(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();
    setPasswordAlert(null);
    const errs: Record<string, string> = {};
    if (!currentPassword) errs.currentPassword = msg("MSG-E001", "Mật khẩu hiện tại");
    if (!newPassword) errs.newPassword = msg("MSG-E001", "Mật khẩu mới");
    else if (!PASSWORD_RE.test(newPassword) || new TextEncoder().encode(newPassword).length > 72) {
      errs.newPassword = msg("MSG-E003");
    }
    if (!confirmPassword) errs.confirmPassword = msg("MSG-E001", "Xác nhận mật khẩu mới");
    else if (confirmPassword !== newPassword) errs.confirmPassword = msg("MSG-E004");

    setPasswordErrors(errs);
    if (Object.keys(errs).length > 0) return;

    setSavingPassword(true);
    try {
      await changePassword({ currentPassword, newPassword });
      passwordChangedRef.current = true;
      logout();
      router.replace("/dang-nhap?changed=1");
    } catch (err) {
      if (err instanceof ApiError && err.fields && Object.keys(err.fields).length > 0) {
        setPasswordErrors(err.fields);
      } else {
        setPasswordAlert(err instanceof ApiError ? err.message : msg("MSG-E999"));
      }
    } finally {
      setSavingPassword(false);
    }
  }

  return (
    <div className="mx-auto max-w-3xl space-y-6">
      <div className="gov-sheet border-t-[3px] border-t-[#16325C] px-6 py-4">
        <h1 className="font-official text-2xl font-bold text-[#172030]">Thông tin cá nhân</h1>
        <p className="mt-1 text-xs text-[#475569]">
          Quản lý thông tin liên hệ và mật khẩu đăng nhập tài khoản cán bộ
        </p>
      </div>

      <section className="gov-sheet space-y-4 p-6" data-testid="profile-info-section">
        <h2 className="border-l-3 border-l-[#16325C] pl-2.5 text-base font-bold text-[#16325C]">
          Thông tin cán bộ & liên hệ
        </h2>
        <dl className="grid gap-x-6 gap-y-2 border-b border-[#D8E0EA] pb-4 text-sm sm:grid-cols-[180px_1fr]">
          <dt className="font-medium text-[#475569]">Họ và tên</dt>
          <dd className="font-semibold text-[#172030]">{user.fullName}</dd>
          <dt className="font-medium text-[#475569]">Tên đăng nhập</dt>
          <dd className="font-mono tabular-nums text-[#172030]">{user.username}</dd>
          <dt className="font-medium text-[#475569]">Vai trò</dt>
          <dd className="text-[#172030]">{ROLE_LABEL[user.role] ?? user.role}</dd>
          {user.agency && (
            <>
              <dt className="font-medium text-[#475569]">Đơn vị công tác</dt>
              <dd className="text-[#172030]">{user.agency}</dd>
            </>
          )}
        </dl>

        <form onSubmit={onSaveProfile} className="space-y-4" noValidate>
          {profileNotice && <Notice>{profileNotice}</Notice>}
          {profileAlert && <Alert>{profileAlert}</Alert>}
          <div className="grid gap-4 sm:grid-cols-2">
            <Field
              label="Email *"
              name="email"
              type="email"
              value={email}
              onChange={(e) => setEmailDraft(e.target.value)}
              error={profileErrors.email}
              autoComplete="email"
            />
            <Field
              label="Số điện thoại *"
              name="phone"
              type="tel"
              value={phone}
              onChange={(e) => setPhoneDraft(e.target.value)}
              error={profileErrors.phone}
              autoComplete="tel"
            />
          </div>
          <div className="flex justify-end">
            <Button type="submit" data-testid="btn-save-profile" disabled={savingProfile}>
              {savingProfile ? "Đang lưu..." : "Lưu thay đổi"}
            </Button>
          </div>
        </form>
      </section>

      <section className="gov-sheet space-y-4 p-6" data-testid="change-password-section">
        <h2 className="border-l-3 border-l-[#D4A017] pl-2.5 text-base font-bold text-[#172030]">Đổi mật khẩu</h2>
        <p className="text-xs text-[#475569]">
          Sau khi đổi mật khẩu thành công, hệ thống sẽ tự động đăng xuất để bạn đăng nhập lại bằng mật khẩu mới.
        </p>
        <form onSubmit={onChangePassword} className="space-y-4" noValidate>
          {passwordAlert && <Alert>{passwordAlert}</Alert>}
          <Field
            label="Mật khẩu hiện tại *"
            name="currentPassword"
            type="password"
            value={currentPassword}
            onChange={(e) => setCurrentPassword(e.target.value)}
            error={passwordErrors.currentPassword}
            autoComplete="current-password"
          />
          <div className="grid gap-4 sm:grid-cols-2">
            <Field
              label="Mật khẩu mới *"
              name="newPassword"
              type="password"
              value={newPassword}
              onChange={(e) => setNewPassword(e.target.value)}
              error={passwordErrors.newPassword}
              autoComplete="new-password"
            />
            <Field
              label="Xác nhận mật khẩu mới *"
              name="confirmPassword"
              type="password"
              value={confirmPassword}
              onChange={(e) => setConfirmPassword(e.target.value)}
              error={passwordErrors.confirmPassword}
              autoComplete="new-password"
            />
          </div>
          <div className="flex justify-end">
            <Button type="submit" data-testid="btn-change-password" disabled={savingPassword}>
              {savingPassword ? "Đang xử lý..." : "Đổi mật khẩu"}
            </Button>
          </div>
        </form>
      </section>
    </div>
  );
}
