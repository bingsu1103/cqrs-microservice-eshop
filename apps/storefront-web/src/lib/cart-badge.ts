export function cartBadgeCount(cart: { totalQuantity: number } | undefined): number {
  return cart?.totalQuantity ?? 0;
}
