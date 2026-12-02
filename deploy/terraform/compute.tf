locals {
  services = jsondecode(file("${path.module}/../services.json"))
}

data "aws_ssm_parameter" "al2023" {
  name = "/aws/service/ami-amazon-linux-latest/al2023-ami-kernel-default-x86_64"
}

resource "aws_instance" "server" {
  ami                         = nonsensitive(data.aws_ssm_parameter.al2023.value)
  instance_type               = "t3.small"
  subnet_id                   = local.subnet_id
  associate_public_ip_address = true
  vpc_security_group_ids      = [aws_security_group.nodes.id, aws_security_group.ingress.id]
  iam_instance_profile        = aws_iam_instance_profile.nodes.name

  root_block_device {
    volume_type = "gp3"
    volume_size = 24
    encrypted   = true
  }

  metadata_options {
    http_tokens                 = "required"
    http_put_response_hop_limit = 1
  }

  tags = {
    Name                = "${var.cluster_name}-server"
    EshopRole           = "server"
    EshopDomain         = var.storefront_domain
    EshopTransferBucket = aws_s3_bucket.ansible.bucket
  }

  lifecycle {
    ignore_changes = [ami]
  }
}

resource "aws_instance" "worker" {
  for_each                    = local.services
  ami                         = nonsensitive(data.aws_ssm_parameter.al2023.value)
  instance_type               = "t3.micro"
  subnet_id                   = local.subnet_id
  associate_public_ip_address = true
  vpc_security_group_ids      = [aws_security_group.nodes.id]
  iam_instance_profile        = aws_iam_instance_profile.nodes.name

  root_block_device {
    volume_type = "gp3"
    volume_size = 20
    encrypted   = true
  }

  metadata_options {
    http_tokens                 = "required"
    http_put_response_hop_limit = 1
  }

  tags = {
    Name         = "${var.cluster_name}-${each.key}"
    EshopRole    = "worker"
    EshopService = each.key
  }

  lifecycle {
    ignore_changes = [ami]
  }
}
