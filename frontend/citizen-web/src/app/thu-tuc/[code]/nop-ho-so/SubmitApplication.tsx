/*
 * SCR-CIT-003 – Màn hình Nộp hồ sơ (DD-SCR-CIT-003). Tải thủ tục và nháp cũ → kê khai Form.io, tải giấy tờ → kiểm
 * tra, lưu, nộp. Trường có trong dữ liệu dân cư được điền sẵn và khóa (API-CIT-010). Nháp chỉ được tạo khi lưu,
 * tải tệp hoặc nộp, không tạo khi mở trang.
 */
"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { use, useCallback, useEffect, useMemo, useRef, useState } from "react";
import { api, ApiError } from "@/lib/api";
import {
  createDraft,
  deleteDocument,
  downloadDocument,
  fetchDocumentBlob,
  getApplication,
  listMyApplications,
  saveDraft,
  submitApplication,
  uploadDocument,
} from "@/lib/applications";
import { formatDate } from "@/lib/format";
import { msg } from "@/lib/messages";
import { applyPrefill, conditionKeys } from "@/lib/prefill";
import type {
  ApplicationDetail,
  ApplicationFormData,
  DocumentInfo,
  PrefillField,
  PrefillResponse,
  Procedure,
} from "@/lib/types";
import { useAuth } from "@/components/AuthProvider";
import { Alert, Button, Notice } from "@/components/ui";
import { DocumentList } from "@/components/DocumentList";
import { FormioFormLazy, type FormioInstance } from "@/components/FormioFormLazy";

function conditionSignature(fields: PrefillField[], data: ApplicationFormData): string {
  return JSON.stringify([...conditionKeys(fields)].map((k) => data[k] ?? null));
}

function errorText(e: unknown): string {
  return e instanceof ApiError ? e.message : msg("MSG-E999");
}

export function SubmitApplication({ params }: { params: Promise<{ code: string }> }) {
  const { code } = use(params);
  const searchParams = useSearchParams();
  const applicationId = searchParams.get("applicationId");
  const { user, loading: authLoading } = useAuth();

  const [procedure, setProcedure] = useState<Procedure | null>(null);
  const [documents, setDocuments] = useState<DocumentInfo[]>([]);
  const [loaded, setLoaded] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [docErrors, setDocErrors] = useState<Record<string, string>>({});
  const [localPreviews, setLocalPreviews] = useState<Record<string, string>>({});
  const [submitted, setSubmitted] = useState<ApplicationDetail | null>(null);
  const [resumed, setResumed] = useState(false);
  const [supplementApp, setSupplementApp] = useState<ApplicationDetail | null>(null);

  const formRef = useRef<FormioInstance | null>(null);
  const dataRef = useRef<ApplicationFormData>({});
  const appRef = useRef<ApplicationDetail | null>(null);
  const creatingRef = useRef<Promise<ApplicationDetail> | null>(null);
  const localPreviewsRef = useRef<Record<string, string>>({});
  const prefillRef = useRef<PrefillField[]>([]);
  const lockedRef = useRef<Set<string>>(new Set());
  const conditionRef = useRef<string>("");

  const currentData = () => formRef.current?.submission?.data ?? dataRef.current;

  useEffect(() => {
    if (!user) return;
    let cancelled = false;
    (async () => {
      try {
        const [proc, target, prefill] = await Promise.all([
          api<Procedure>(`/api/procedures/${code}`),
          applicationId
            ? getApplication(applicationId)
            : listMyApplications({ status: "DRAFT", procedureCode: code, size: 1 }).then((drafts) =>
                drafts.items[0] ? getApplication(drafts.items[0].id) : null,
              ),
          api<PrefillResponse>(`/api/citizen-registry/me/prefill?procedureCode=${encodeURIComponent(code)}`).catch(
            () => null,
          ),
        ]);
        if (cancelled) return;
        prefillRef.current = prefill?.found ? prefill.fields : [];
        if (target && (target.status === "DRAFT" || target.status === "NEED_SUPPLEMENT")) {
          setProcedure({
            ...proc,
            formSchema: target.formSchema,
            requiredDocuments: target.requiredDocuments,
          });
          appRef.current = target;
          dataRef.current = target.formData;
          setDocuments(target.documents);
          if (target.status === "NEED_SUPPLEMENT") {
            setSupplementApp(target);
          } else {
            setResumed(true);
          }
        } else {
          setProcedure(proc);
        }
        setLoaded(true);
      } catch (e) {
        if (!cancelled) setError(errorText(e));
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [code, applicationId, user]);

  // eslint-disable-next-line react-hooks/exhaustive-deps
  const initialSubmission = useMemo(() => ({ data: dataRef.current }), [loaded]);

  const prefill = useCallback(() => {
    const form = formRef.current;
    if (!form || prefillRef.current.length === 0) return;
    applyPrefill(form, prefillRef.current, lockedRef.current);
    conditionRef.current = conditionSignature(prefillRef.current, form.submission.data);
  }, []);

  const ensureApplication = useCallback(async (): Promise<ApplicationDetail> => {
    if (appRef.current) return appRef.current;
    if (!creatingRef.current) {
      creatingRef.current = createDraft(code, currentData()).then((app) => {
        appRef.current = app;
        return app;
      });
      creatingRef.current.catch(() => {
        creatingRef.current = null;
      });
    }
    return creatingRef.current;
  }, [code]);

  async function run(action: () => Promise<void>) {
    setBusy(true);
    setError(null);
    setNotice(null);
    try {
      await action();
    } catch (e) {
      setError(errorText(e));
    } finally {
      setBusy(false);
    }
  }

  useEffect(() => {
    const map = localPreviewsRef.current;
    return () => {
      for (const url of Object.values(map)) URL.revokeObjectURL(url);
    };
  }, []);

  const onSaveDraft = () =>
    run(async () => {
      if (appRef.current) {
        const saved = await saveDraft(appRef.current.id, currentData());
        appRef.current = saved;
      } else {
        await ensureApplication();
      }
      setNotice(msg("MSG-I003"));
    });

  const onUpload = (docCode: string, file: File) => {
    setDocErrors((m) => {
      const rest = { ...m };
      delete rest[docCode];
      return rest;
    });
    return run(async () => {
      const app = await ensureApplication();
      try {
        const doc = await uploadDocument(app.id, docCode, file);
        if (file.type.startsWith("image/") || /\.(jpe?g|png|gif|webp|bmp)$/i.test(file.name)) {
          const url = URL.createObjectURL(file);
          localPreviewsRef.current[doc.id] = url;
          setLocalPreviews((m) => ({ ...m, [doc.id]: url }));
        }
        setDocuments((list) => [...list, doc]);
      } catch (e) {
        setDocErrors((m) => ({ ...m, [docCode]: errorText(e) }));
      }
    });
  };

  const onDelete = (doc: DocumentInfo) =>
    run(async () => {
      if (!appRef.current) return;
      try {
        await deleteDocument(appRef.current.id, doc.id);
        const localUrl = localPreviewsRef.current[doc.id];
        if (localUrl) {
          URL.revokeObjectURL(localUrl);
          delete localPreviewsRef.current[doc.id];
          setLocalPreviews((m) => {
            const rest = { ...m };
            delete rest[doc.id];
            return rest;
          });
        }
        setDocuments((list) => list.filter((d) => d.id !== doc.id));
      } catch (e) {
        setDocErrors((m) => ({ ...m, [doc.docCode]: errorText(e) }));
      }
    });

  const onDownload = (doc: DocumentInfo) =>
    run(async () => {
      if (appRef.current) await downloadDocument(appRef.current.id, doc);
    });

  const onFetchPreview = useCallback((doc: DocumentInfo) => {
    const id = appRef.current?.id;
    if (!id) return Promise.reject(new Error("Missing application id"));
    return fetchDocumentBlob(id, doc.id);
  }, []);

  const onSubmit = async () => {
    setError(null);
    setNotice(null);
    try {
      await formRef.current?.submit();
      formRef.current?.setAlert(false);
    } catch {
      return;
    }
    await run(async () => {
      const app = await ensureApplication();
      await saveDraft(app.id, currentData());
      try {
        const done = await submitApplication(app.id);
        setDocErrors({});
        setSubmitted(done);
      } catch (e) {
        if (e instanceof ApiError && e.code === "MSG-E015" && e.fields) setDocErrors(e.fields);
        throw e;
      }
    });
  };

  if (authLoading) return <p className="text-sm text-[#57534E]">Đang tải...</p>;
  if (!user) {
    return (
      <div className="gov-sheet p-5 text-sm">
        Vui lòng{" "}
        <Link href="/dang-nhap" className="font-semibold text-[#A61C1C] underline">
          đăng nhập
        </Link>{" "}
        để nộp hồ sơ.
      </div>
    );
  }
  if (!procedure) return error ? <Alert>{error}</Alert> : <p className="text-sm text-[#57534E]">Đang tải...</p>;

  if (submitted) {
    return (
      <div className="gov-sheet space-y-4 border-t-[3px] border-t-[#166534] p-6" data-testid="submit-success">
        <Notice>{msg("MSG-I002", submitted.code ?? "", formatDate(submitted.dueDate))}</Notice>
        <div className="flex flex-wrap gap-3 text-sm">
          <Link
            href={`/ho-so/${submitted.id}`}
            className="rounded border border-[#8B1515] bg-[#A61C1C] px-4 py-2 font-semibold text-white hover:bg-[#851414]"
          >
            Xem hồ sơ
          </Link>
          <Link
            href="/ho-so"
            className="rounded border border-[#D6CFC2] bg-white px-4 py-2 font-medium text-[#1C1917] hover:bg-[#FAF7F2]"
          >
            Hồ sơ của tôi
          </Link>
        </div>
      </div>
    );
  }

  return (
    <article className="space-y-5">
      <Link href={`/thu-tuc/${code}`} className="inline-block text-sm font-medium text-[#8B1515] hover:underline">
        ← {procedure.name}
      </Link>
      <div className="gov-sheet border-t-[3px] border-t-[#A61C1C] px-5 py-4">
        <h1 className="font-official text-2xl font-bold text-[#1C1917]">
          {supplementApp ? `Sửa hồ sơ ${supplementApp.code ?? ""}: ${procedure.name}` : `Nộp hồ sơ: ${procedure.name}`}
        </h1>
        {resumed && (
          <p className="mt-1 text-xs font-medium text-[#57534E]">Đang tiếp tục hồ sơ nháp đã lưu.</p>
        )}
        {supplementApp && (
          <div
            role="status"
            data-testid="supplement-request-note"
            className="mt-3 rounded border border-[#F59E0B] bg-[#FFFBEB] px-4 py-3 text-sm text-[#92400E]"
          >
            <span className="font-semibold">Nội dung cán bộ yêu cầu sửa: </span>
            <span className="whitespace-pre-wrap">{supplementApp.officerNote ?? "Vui lòng kiểm tra và chỉnh sửa lại thông tin."}</span>
          </div>
        )}
      </div>

      <section className="gov-sheet p-5">
        <h2 className="mb-4 border-l-3 border-l-[#A61C1C] pl-2.5 text-base font-bold text-[#7A1111]">
          Tờ khai điện tử
        </h2>
        {procedure.formSchema && (
          <FormioFormLazy
            schema={procedure.formSchema}
            submission={initialSubmission}
            onReady={(instance) => {
              formRef.current = instance;
              prefill();
            }}
            onChange={(data) => {
              dataRef.current = data;
              if (formRef.current && conditionSignature(prefillRef.current, data) !== conditionRef.current) prefill();
            }}
          />
        )}
      </section>

      <section className="space-y-2.5">
        <h2 className="border-l-3 border-l-[#A61C1C] pl-2.5 text-base font-bold text-[#7A1111]">
          Thành phần hồ sơ
        </h2>
        <DocumentList
          requiredDocuments={procedure.requiredDocuments}
          documents={documents}
          editable
          busy={busy}
          errors={docErrors}
          localPreviews={localPreviews}
          fetchPreview={onFetchPreview}
          onUpload={onUpload}
          onDelete={onDelete}
          onDownload={onDownload}
        />
      </section>

      {error && <Alert>{error}</Alert>}
      {notice && <Notice>{notice}</Notice>}

      <div className="gov-sheet flex flex-wrap items-center justify-end gap-3 bg-[#FAF7F2] px-5 py-4">
        <button
          type="button"
          onClick={onSaveDraft}
          disabled={busy || !loaded}
          className="rounded border border-[#A61C1C] bg-white px-4 py-2 text-sm font-semibold text-[#8B1515] transition-colors hover:bg-[#FAF5EF] disabled:opacity-60"
        >
          Lưu nháp
        </button>
        <Button type="button" onClick={onSubmit} disabled={busy || !loaded}>
          {supplementApp ? "Nộp lại hồ sơ" : "Nộp hồ sơ"}
        </Button>
      </div>
    </article>
  );
}
