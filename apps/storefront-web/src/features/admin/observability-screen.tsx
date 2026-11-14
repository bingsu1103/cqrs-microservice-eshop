"use client";

import { useQuery } from "@tanstack/react-query";
import { operationsApi, operationsKeys } from "@/api/operations/queries";
import { formatDateTime } from "@/lib/format";

export function ObservabilityScreen() {
  const overview = useQuery({ queryKey: operationsKeys.overview, queryFn: operationsApi.overview, refetchInterval: 30_000 });
  return <><header className="admin-page-heading"><div><p>Operations / Readiness</p><h1>Technical operations</h1><span>Gateway tổng hợp readiness với timeout; Actuator payload không được proxy ra browser.</span></div>{overview.data && <span className="data-health">Kiểm tra {formatDateTime(overview.data.checkedAt)}</span>}</header>{overview.isPending ? <div className="service-grid">{Array.from({ length: 6 }, (_, index) => <div className="skeleton" key={index}/>)}</div> : overview.isError ? <div className="admin-alert danger"><div><strong>Không thể tải operations overview</strong><p>{overview.error.message}</p></div><button className="button secondary" onClick={() => void overview.refetch()}>Thử lại</button></div> : <div className="service-grid">{overview.data.services.map((service) => <div key={service.service}><span>{service.service}</span><strong className={service.status === "UP" ? "service-up" : "service-down"}>{service.status}</strong><small>{service.latencyMs} ms</small></div>)}</div>}<section className="admin-form-card operations-boundary"><h2>Ranh giới dữ liệu</h2><p>Màn hình chỉ hiển thị readiness của từng HTTP service. Kafka lag, database pool và correlation search cần metrics/log backend chuyên dụng; giao diện không suy đoán các giá trị đó.</p></section></>;
}
