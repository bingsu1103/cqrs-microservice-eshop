export const formatMoney = (amount: number, currency = "VND") => new Intl.NumberFormat("vi-VN", {
  style: "currency",
  currency,
  maximumFractionDigits: 0,
}).format(amount);

export const formatDateTime = (value: string | Date) => new Intl.DateTimeFormat("vi-VN", {
  dateStyle: "short",
  timeStyle: "short",
  timeZone: "Asia/Ho_Chi_Minh",
}).format(new Date(value));
