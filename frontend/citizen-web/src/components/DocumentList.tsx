/*
 * Danh sách thành phần hồ sơ và tệp đính kèm (SCR-CIT-003, SCR-CIT-005). Chế độ sửa có chọn/xóa tệp, chế độ chỉ
 * đọc chỉ tải về. Ảnh tải dạng Blob (kèm JWT) để xem trước; Object URL được thu hồi khi không dùng.
 */
"use client";

import { useEffect, useRef, useState } from "react";
import type { DocumentInfo, RequiredDocument } from "@/lib/types";
import { formatSize } from "@/lib/format";

const DEFAULT_TYPES = ["pdf", "jpg", "jpeg", "png"];
const IMAGE_EXT = /\.(jpe?g|png|gif|webp|bmp)$/i;

function isImageDoc(doc: DocumentInfo): boolean {
  return Boolean(doc.contentType?.toLowerCase().startsWith("image/") || IMAGE_EXT.test(doc.fileName));
}

type Props = {
  requiredDocuments: RequiredDocument[];
  documents: DocumentInfo[];
  editable?: boolean;
  busy?: boolean;
  errors?: Record<string, string>;
  onUpload?: (docCode: string, file: File) => void;
  onDelete?: (doc: DocumentInfo) => void;
  onDownload: (doc: DocumentInfo) => void;
  fetchPreview?: (doc: DocumentInfo) => Promise<Blob>;
  localPreviews?: Record<string, string>;
};

export function DocumentList({
  requiredDocuments,
  documents,
  editable,
  busy,
  errors,
  onUpload,
  onDelete,
  onDownload,
  fetchPreview,
  localPreviews,
}: Props) {
  const [fetchedUrls, setFetchedUrls] = useState<Record<string, string>>({});
  const [failedIds, setFailedIds] = useState<Record<string, boolean>>({});
  const [lightboxDoc, setLightboxDoc] = useState<DocumentInfo | null>(null);

  const fetchedUrlsRef = useRef<Record<string, string>>({});
  const failedIdsRef = useRef<Record<string, boolean>>({});
  const inFlightRef = useRef<Set<string>>(new Set());
  const documentsRef = useRef<DocumentInfo[]>(documents);

  useEffect(() => {
    documentsRef.current = documents;
  }, [documents]);

  useEffect(() => {
    let cancelled = false;
    const currentIds = new Set(documents.map((d) => d.id));

    const removedIds = Object.keys(fetchedUrlsRef.current).filter((id) => !currentIds.has(id));
    if (removedIds.length > 0) {
      for (const id of removedIds) {
        URL.revokeObjectURL(fetchedUrlsRef.current[id]);
        delete fetchedUrlsRef.current[id];
        delete failedIdsRef.current[id];
      }
      Promise.resolve().then(() => {
        if (cancelled) return;
        setFetchedUrls((prev) => {
          const next = { ...prev };
          for (const id of removedIds) delete next[id];
          return next;
        });
      });
    }

    if (!fetchPreview) {
      return () => {
        cancelled = true;
      };
    }

    for (const doc of documents) {
      if (!isImageDoc(doc)) continue;
      if (localPreviews?.[doc.id]) continue;
      if (fetchedUrlsRef.current[doc.id]) continue;
      if (failedIdsRef.current[doc.id]) continue;
      if (inFlightRef.current.has(doc.id)) continue;

      inFlightRef.current.add(doc.id);
      fetchPreview(doc)
        .then((blob) => {
          const url = URL.createObjectURL(blob);
          const stillExists = documentsRef.current.some((d) => d.id === doc.id);
          if (cancelled || !stillExists) {
            URL.revokeObjectURL(url);
            return;
          }
          fetchedUrlsRef.current[doc.id] = url;
          setFetchedUrls((prev) => ({ ...prev, [doc.id]: url }));
        })
        .catch(() => {
          if (cancelled) return;
          failedIdsRef.current[doc.id] = true;
          setFailedIds((prev) => ({ ...prev, [doc.id]: true }));
        })
        .finally(() => {
          inFlightRef.current.delete(doc.id);
        });
    }

    return () => {
      cancelled = true;
    };
  }, [documents, fetchPreview, localPreviews]);

  useEffect(() => {
    const urlsMap = fetchedUrlsRef.current;
    return () => {
      for (const url of Object.values(urlsMap)) {
        URL.revokeObjectURL(url);
      }
    };
  }, []);

  const activeLightboxDoc =
    lightboxDoc && documents.some((d) => d.id === lightboxDoc.id) ? lightboxDoc : null;
  const lightboxUrl = activeLightboxDoc
    ? localPreviews?.[activeLightboxDoc.id] ?? fetchedUrls[activeLightboxDoc.id]
    : undefined;

  useEffect(() => {
    if (!activeLightboxDoc) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") setLightboxDoc(null);
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [activeLightboxDoc]);

  if (requiredDocuments.length === 0) {
    return (
      <p className="gov-sheet px-4 py-3 text-sm text-[#57534E]">
        Thủ tục này không yêu cầu giấy tờ đính kèm.
      </p>
    );
  }

  return (
    <>
      <ul className="gov-sheet divide-y divide-[#E2DCD0]" data-testid="document-list">
        {requiredDocuments.map((rd) => {
          const files = documents.filter((d) => d.docCode === rd.code);
          const imageFiles = files.filter(isImageDoc);
          const otherFiles = files.filter((f) => !isImageDoc(f));
          const types = rd.fileTypes ?? DEFAULT_TYPES;
          const error = errors?.[rd.code];
          const isPortrait3x4 = rd.code === "ANH_CHAN_DUNG_3X4";

          return (
            <li key={rd.code} className="space-y-2.5 p-4 text-sm" data-testid={`doc-row-${rd.code}`}>
              <div className="flex flex-wrap items-start justify-between gap-3">
                <div className="flex-1">
                  <span className="font-semibold text-[#1C1917]">{rd.name}</span>{" "}
                  {rd.required ? (
                    <b className="text-[#A61C1C]">(bắt buộc)</b>
                  ) : (
                    <i className="text-[#57534E]">{rd.note ? `(${rd.note})` : "(nếu có)"}</i>
                  )}
                  {editable && (
                    <div className="mt-0.5 text-xs text-[#78716C]">
                      Định dạng {types.join(", ").toUpperCase()}, tối đa{" "}
                      {rd.maxSizeKb ? `${rd.maxSizeKb} KB` : "10 MB"}
                    </div>
                  )}
                </div>
                {editable && (
                  <label
                    className={`cursor-pointer rounded border border-[#A61C1C] bg-[#FAF5EF] px-3 py-1.5 text-xs font-semibold text-[#8B1515] transition-colors hover:bg-[#A61C1C] hover:text-white ${
                      busy ? "pointer-events-none opacity-60" : ""
                    }`}
                  >
                    Chọn tệp
                    <input
                      type="file"
                      className="hidden"
                      data-testid={`file-input-${rd.code}`}
                      accept={types.map((t) => `.${t}`).join(",")}
                      disabled={busy}
                      onChange={(e) => {
                        const file = e.target.files?.[0];
                        e.target.value = "";
                        if (file) onUpload?.(rd.code, file);
                      }}
                    />
                  </label>
                )}
              </div>

              {imageFiles.length > 0 && (
                <div className="flex flex-wrap gap-3">
                  {imageFiles.map((f) => {
                    const previewUrl = localPreviews?.[f.id] ?? fetchedUrls[f.id];
                    const failed = Boolean(failedIds[f.id]);
                    return (
                      <div
                        key={f.id}
                        data-testid={`doc-preview-card-${f.id}`}
                        className={`flex flex-col overflow-hidden rounded border border-[#E2DCD0] bg-[#FAF7F2] ${
                          isPortrait3x4 ? "w-32" : "w-48"
                        }`}
                      >
                        <button
                          type="button"
                          disabled={!previewUrl}
                          onClick={() => previewUrl && setLightboxDoc(f)}
                          aria-label={`Phóng to ảnh ${f.fileName}`}
                          className={`group relative flex items-center justify-center overflow-hidden border-b border-[#E2DCD0] bg-white p-1 ${
                            isPortrait3x4 ? "aspect-[3/4] w-full" : "h-32 w-full"
                          } ${previewUrl ? "cursor-zoom-in" : "cursor-default"}`}
                        >
                          {previewUrl ? (
                            // eslint-disable-next-line @next/next/no-img-element
                            <img
                              src={previewUrl}
                              alt={f.fileName}
                              data-testid={`doc-preview-img-${f.id}`}
                              className="h-full w-full bg-white object-contain transition-transform duration-150 group-hover:scale-[1.02]"
                            />
                          ) : failed ? (
                            <span className="px-2 text-center text-[11px] text-[#B91C1C]">
                              Không tải được ảnh xem trước
                            </span>
                          ) : (
                            <span className="px-2 text-center text-[11px] text-[#78716C]">Đang tải ảnh...</span>
                          )}
                        </button>
                        <div className="space-y-1 p-2 text-xs">
                          <div className="flex items-baseline justify-between gap-1.5">
                            <button
                              type="button"
                              title={f.fileName}
                              onClick={() => onDownload(f)}
                              className="min-w-0 truncate text-left font-medium text-[#8B1515] hover:underline"
                            >
                              {f.fileName}
                            </button>
                            <span className="shrink-0 whitespace-nowrap text-[11px] tabular-nums text-[#78716C]">
                              ({formatSize(f.sizeBytes)})
                            </span>
                          </div>
                          <div className="flex items-center justify-between gap-2 text-[11px]">
                            {previewUrl ? (
                              <button
                                type="button"
                                onClick={() => setLightboxDoc(f)}
                                className="whitespace-nowrap font-medium text-[#8B1515] hover:underline"
                              >
                                Xem lớn
                              </button>
                            ) : (
                              <span />
                            )}
                            {editable && (
                              <button
                                type="button"
                                disabled={busy}
                                className="whitespace-nowrap font-medium text-[#57534E] hover:text-[#A61C1C]"
                                onClick={() => onDelete?.(f)}
                              >
                                Xóa
                              </button>
                            )}
                          </div>
                        </div>
                      </div>
                    );
                  })}
                </div>
              )}

              {otherFiles.length > 0 && (
                <ul className="space-y-1.5 rounded border border-[#EFECE6] bg-[#FAF7F2] px-3 py-2">
                  {otherFiles.map((f) => (
                    <li key={f.id} className="flex items-center justify-between gap-2 text-xs">
                      <div className="flex items-center gap-2">
                        <button
                          type="button"
                          className="font-medium text-[#8B1515] hover:underline"
                          onClick={() => onDownload(f)}
                        >
                          {f.fileName}
                        </button>
                        <span className="tabular-nums text-[#78716C]">({formatSize(f.sizeBytes)})</span>
                      </div>
                      {editable && (
                        <button
                          type="button"
                          disabled={busy}
                          className="font-medium text-[#57534E] hover:text-[#A61C1C]"
                          onClick={() => onDelete?.(f)}
                        >
                          Xóa
                        </button>
                      )}
                    </li>
                  ))}
                </ul>
              )}

              {error && (
                <p className="text-xs font-medium text-[#B91C1C]" data-testid={`doc-error-${rd.code}`}>
                  {error}
                </p>
              )}
            </li>
          );
        })}
      </ul>

      {activeLightboxDoc && lightboxUrl && (
        <div
          role="dialog"
          aria-modal="true"
          aria-label={`Xem trước ${activeLightboxDoc.fileName}`}
          data-testid="image-lightbox"
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 p-4"
          onClick={() => setLightboxDoc(null)}
        >
          <div
            className="flex max-h-[92vh] w-full max-w-3xl flex-col overflow-hidden rounded border border-[#E2DCD0] bg-white shadow-xl"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex flex-wrap items-center justify-between gap-3 border-b border-[#E2DCD0] bg-[#FAF5EF] px-4 py-2.5">
              <div className="min-w-0 flex-1">
                <p className="truncate text-sm font-semibold text-[#1C1917]">{activeLightboxDoc.fileName}</p>
                <p className="text-xs tabular-nums text-[#57534E]">{formatSize(activeLightboxDoc.sizeBytes)}</p>
              </div>
              <div className="flex items-center gap-2 text-xs">
                <button
                  type="button"
                  onClick={() => onDownload(activeLightboxDoc)}
                  className="rounded border border-[#A61C1C] bg-white px-3 py-1.5 font-semibold text-[#8B1515] hover:bg-[#FAF5EF]"
                >
                  Tải về
                </button>
                <button
                  type="button"
                  onClick={() => setLightboxDoc(null)}
                  className="rounded border border-[#8B1515] bg-[#A61C1C] px-3 py-1.5 font-semibold text-white hover:bg-[#851414]"
                >
                  Đóng
                </button>
              </div>
            </div>
            <div className="flex flex-1 items-center justify-center overflow-auto bg-[#F7F5F0] p-4">
              {/* eslint-disable-next-line @next/next/no-img-element */}
              <img
                src={lightboxUrl}
                alt={activeLightboxDoc.fileName}
                className="max-h-[75vh] max-w-full rounded border border-[#E2DCD0] bg-white object-contain"
              />
            </div>
          </div>
        </div>
      )}
    </>
  );
}
