variable "aws_region" {
  description = "AWS region used by the cluster and by GitHub Actions."
  type        = string
}

variable "cluster_name" {
  description = "Cluster name, unique within the AWS account and region."
  type        = string
  default     = "eshop-prod"

  validation {
    condition     = can(regex("^[a-z][a-z0-9-]{1,20}[a-z0-9]$", var.cluster_name))
    error_message = "Use 3–22 lowercase letters, digits or hyphens, beginning with a letter."
  }
}

variable "vpc_cidr" {
  description = "VPC and single subnet CIDR. Keep it separate from K3s pod and service CIDRs and external networks."
  type        = string
  default     = "10.80.0.0/24"

  validation {
    condition     = can(cidrnetmask(var.vpc_cidr))
    error_message = "Use an IPv4 CIDR."
  }
}

variable "existing_public_subnet_id" {
  description = "Optional existing public subnet with an internet gateway and connectivity to external service endpoints."
  type        = string
  default     = null
}

variable "route53_zone_id" {
  description = "ID of the existing public Route 53 hosted zone."
  type        = string
}

variable "storefront_domain" {
  description = "Public hostname in the provided zone, without a scheme or trailing dot."
  type        = string

  validation {
    condition     = can(regex("^([a-z0-9]([a-z0-9-]*[a-z0-9])?\\.)+[a-z0-9]([a-z0-9-]*[a-z0-9])?$", var.storefront_domain))
    error_message = "Use a lowercase FQDN, such as shop.example.com."
  }
}

variable "github_repository" {
  description = "GitHub owner/repository, with the same capitalization as on GitHub."
  type        = string
}

variable "github_oidc_provider_arn" {
  description = "Existing GitHub OIDC provider ARN when the AWS account already has one."
  type        = string
  default     = null
}
