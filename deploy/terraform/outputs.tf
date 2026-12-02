output "github_deploy_role_arn" {
  value = aws_iam_role.deploy.arn
}

output "storefront_url" {
  value = "https://${var.storefront_domain}"
}

output "storefront_public_ip" {
  value = aws_eip.storefront.public_ip
}

output "nodes_security_group_id" {
  value = aws_security_group.nodes.id
}
