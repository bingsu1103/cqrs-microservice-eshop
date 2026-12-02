locals {
  create_network = var.existing_public_subnet_id == null
  subnet_id      = local.create_network ? aws_subnet.cluster[0].id : data.aws_subnet.existing[0].id
  vpc_id         = local.create_network ? aws_vpc.cluster[0].id : data.aws_subnet.existing[0].vpc_id
}

data "aws_subnet" "existing" {
  count = local.create_network ? 0 : 1
  id    = var.existing_public_subnet_id
}

resource "aws_vpc" "cluster" {
  count                = local.create_network ? 1 : 0
  cidr_block           = var.vpc_cidr
  enable_dns_support   = true
  enable_dns_hostnames = true

  tags = { Name = var.cluster_name }
}

resource "aws_subnet" "cluster" {
  count      = local.create_network ? 1 : 0
  vpc_id     = aws_vpc.cluster[0].id
  cidr_block = var.vpc_cidr

  tags = { Name = var.cluster_name }
}

resource "aws_internet_gateway" "cluster" {
  count  = local.create_network ? 1 : 0
  vpc_id = aws_vpc.cluster[0].id
}

resource "aws_route_table" "cluster" {
  count  = local.create_network ? 1 : 0
  vpc_id = aws_vpc.cluster[0].id

  route {
    cidr_block = "0.0.0.0/0"
    gateway_id = aws_internet_gateway.cluster[0].id
  }
}

resource "aws_route_table_association" "cluster" {
  count          = local.create_network ? 1 : 0
  subnet_id      = aws_subnet.cluster[0].id
  route_table_id = aws_route_table.cluster[0].id
}

resource "aws_security_group" "nodes" {
  name        = "${var.cluster_name}-nodes"
  description = "Private node traffic for K3s and Flannel"
  vpc_id      = local.vpc_id
}

resource "aws_vpc_security_group_ingress_rule" "node_tcp" {
  for_each                     = toset(["6443", "10250"])
  security_group_id            = aws_security_group.nodes.id
  referenced_security_group_id = aws_security_group.nodes.id
  ip_protocol                  = "tcp"
  from_port                    = tonumber(each.key)
  to_port                      = tonumber(each.key)
}

resource "aws_vpc_security_group_ingress_rule" "flannel" {
  security_group_id            = aws_security_group.nodes.id
  referenced_security_group_id = aws_security_group.nodes.id
  ip_protocol                  = "udp"
  from_port                    = 8472
  to_port                      = 8472
}

resource "aws_vpc_security_group_egress_rule" "nodes" {
  security_group_id = aws_security_group.nodes.id
  cidr_ipv4         = "0.0.0.0/0"
  ip_protocol       = "-1"
}

resource "aws_security_group" "ingress" {
  name        = "${var.cluster_name}-ingress"
  description = "Public HTTP and HTTPS entrypoint on the K3s server"
  vpc_id      = local.vpc_id
}

resource "aws_vpc_security_group_ingress_rule" "http" {
  for_each          = toset(["80", "443"])
  security_group_id = aws_security_group.ingress.id
  cidr_ipv4         = "0.0.0.0/0"
  ip_protocol       = "tcp"
  from_port         = tonumber(each.key)
  to_port           = tonumber(each.key)
}

resource "aws_eip" "storefront" {
  domain   = "vpc"
  instance = aws_instance.server.id

  depends_on = [aws_internet_gateway.cluster]
}

data "aws_route53_zone" "public" {
  zone_id      = var.route53_zone_id
  private_zone = false
}

resource "aws_route53_record" "storefront" {
  zone_id = data.aws_route53_zone.public.zone_id
  name    = var.storefront_domain
  type    = "A"
  ttl     = 60
  records = [aws_eip.storefront.public_ip]

  lifecycle {
    precondition {
      condition     = trimsuffix(data.aws_route53_zone.public.name, ".") == var.storefront_domain || endswith(var.storefront_domain, ".${trimsuffix(data.aws_route53_zone.public.name, ".")}")
      error_message = "The storefront hostname must belong to the selected Route 53 zone."
    }
  }
}
