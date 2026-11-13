import Link from "next/link";
const steps=[{label:"Giỏ hàng",href:"/checkout/kiem-tra"},{label:"Giao hàng",href:"/checkout/giao-hang"},{label:"Thanh toán",href:"/checkout/thanh-toan"},{label:"Hoàn tất",href:"#"}];
export function CheckoutSteps({current}:{current:number}){return <ol className="checkout-steps" aria-label="Tiến trình thanh toán">{steps.map((step,index)=><li className={index<current?"complete":index===current?"active":""} key={step.label}><span>{index<current?"✓":index+1}</span>{index<current?<Link href={step.href}>{step.label}</Link>:<strong>{step.label}</strong>}</li>)}</ol>}
