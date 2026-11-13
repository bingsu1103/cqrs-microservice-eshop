"use client";

import { createContext, useCallback, useContext, useMemo, useSyncExternalStore } from "react";
import { shippingAddressSchema, type ShippingAddress } from "@/api/order/schemas";

type CheckoutState={address:ShippingAddress|null;setAddress:(address:ShippingAddress)=>void;ready:boolean};
const CheckoutContext=createContext<CheckoutState|null>(null);
const KEY="technology-eshop.checkout.address";
const EVENT="technology-eshop:checkout-address";

function subscribe(listener:()=>void){window.addEventListener("storage",listener);window.addEventListener(EVENT,listener);return()=>{window.removeEventListener("storage",listener);window.removeEventListener(EVENT,listener)}}
function snapshot(){return sessionStorage.getItem(KEY)??""}
function serverSnapshot(){return ""}

export function CheckoutProvider({children}:{children:React.ReactNode}){
 const raw=useSyncExternalStore(subscribe,snapshot,serverSnapshot);
 const address=useMemo(()=>{try{const parsed=shippingAddressSchema.safeParse(JSON.parse(raw||"null"));return parsed.success?parsed.data:null}catch{return null}},[raw]);
 const setAddress=useCallback((next:ShippingAddress)=>{sessionStorage.setItem(KEY,JSON.stringify(next));window.dispatchEvent(new Event(EVENT))},[]);
 const value=useMemo<CheckoutState>(()=>({address,setAddress,ready:true}),[address,setAddress]);
 return <CheckoutContext.Provider value={value}>{children}</CheckoutContext.Provider>;
}

export function useCheckout(){const value=useContext(CheckoutContext);if(!value)throw new Error("useCheckout must be used inside CheckoutProvider");return value}
