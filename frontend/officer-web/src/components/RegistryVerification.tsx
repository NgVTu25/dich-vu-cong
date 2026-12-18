/* Khối đối chiếu dữ liệu dân cư của chi tiết hồ sơ (DD-SCR-OFF-002 bước 4–9, SCR-OFF-002 mục 6–10). */
"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import { ApiError } from "@/lib/api";
import { formatDateTime } from "@/lib/format";
import { msg } from "@/lib/messages";
import type { VerificationResult } from "@/lib/types";
import { getVerification } from "@/lib/verification";
import { Alert } from "./ui";
import { VerificationSummaryLine, VerificationTable } from "./VerificationTable";

export function RegistryVerification({
  applicationId,
  onResult,
}: {
  applicationId: string;
  onResult?: (result: VerificationResult) => void;
}) {
  const [result, setResult] = useState<VerificationResult | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(true);
  const callRef = useRef(0);
  const onResultRef = useRef(onResult);

  useEffect(() => {
    onResultRef.current = onResult;
  }, [onResult]);

  const fetchResult = useCallback(() => {
    const call = ++callRef.current;
    getVerification(applicationId)
      .then((r) => {
        if (call !== callRef.current) return;
        setResult(r);
        setError(null);
        onResultRef.current?.(r);
      })
      .catch((e) => {
        if (call === callRef.current) setError(e instanceof ApiError ? e.message : msg("MSG-E999"));
      })
      .finally(() => {
        if (call === callRef.current) setBusy(false);
      });
  }, [applicationId]);

  useEffect(() => {
    fetchResult();
  }, [fetchResult]);

  const load = () => {
    setBusy(true);
    setError(null);
    fetchResult();
  };

  if (result && !result.applicable && !error) return null;

  return (
    <section
      className="gov-sheet space-y-4 border-t-[3px] border-t-[#16325C] p-5"
      data-testid="registry-verification"
    >
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="border-l-3 border-l-[#16325C] pl-2.5 text-base font-bold text-[#16325C]">
            Đối chiếu dữ liệu dân cư
          </h2>
          {result && result.applicable && (
            <p className="mt-1 pl-3 text-xs text-[#64748B]" data-testid="verification-checked-at">
              Đối chiếu lúc {formatDateTime(result.checkedAt)}
            </p>
          )}
        </div>
        <button
          type="button"
          onClick={load}
          disabled={busy}
          className="rounded border border-[#16325C] bg-[#EEF2F7] px-3.5 py-1.5 text-sm font-semibold text-[#16325C] transition-colors hover:bg-[#16325C] hover:text-white disabled:opacity-60"
        >
          Kiểm tra lại
        </button>
      </div>
      {busy && !result && <p className="text-sm text-[#475569]">Đang đối chiếu...</p>}
      {error && <Alert>{error}</Alert>}
      {result && result.applicable && (
        <>
          <VerificationSummaryLine summary={result.summary} />
          {result.subjects.map((s) => (
            <div key={s.name} className="space-y-2" data-testid={`verification-subject-${s.name}`}>
              <h3 className="text-sm font-bold text-[#1E293B]">
                {s.label}
                {s.citizenId ? ` (${s.citizenId})` : ""}
              </h3>
              {!s.found && (
                <p className="rounded border border-[#FDE68A] bg-[#FEFCE8] px-3 py-1.5 text-sm text-[#92400E]">
                  {msg("MSG-I004", s.label)}
                </p>
              )}
              <VerificationTable items={result.items.filter((i) => i.subject === s.name)} />
            </div>
          ))}
        </>
      )}
    </section>
  );
}
