import { CheckoutProvider } from "@/features/checkout/checkout-provider";
export default function CheckoutLayout({children}:{children:React.ReactNode}){return <CheckoutProvider>{children}</CheckoutProvider>}
