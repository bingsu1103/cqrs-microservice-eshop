#!/usr/bin/env python3
"""Build the Ansible inventory from running EC2 instances tagged by Terraform."""

import ipaddress
import json
import os
from pathlib import Path
import re
import subprocess
import sys


def tag_map(instance):
    return {pair["Key"]: pair["Value"] for pair in instance.get("Tags", [])}


def host_vars(instance):
    instance_id = instance["InstanceId"]
    if not re.fullmatch(r"i-[0-9a-f]+", instance_id):
        raise ValueError(f"Invalid EC2 instance ID: {instance_id}")
    private_ip = str(ipaddress.IPv4Address(instance["PrivateIpAddress"]))
    return {
        "ansible_host": instance_id,
        "ansible_aws_ssm_instance_id": instance_id,
        "node_private_ip": private_ip,
    }


def build_inventory(instances, services, cluster, region):
    servers = []
    workers = {}
    for instance in instances:
        tags = tag_map(instance)
        role = tags.get("EshopRole")
        if role == "server":
            servers.append(instance)
        elif role == "worker":
            name = tags.get("EshopService")
            if name not in services or name in workers:
                raise ValueError(f"Unexpected or duplicate worker: {name}")
            worker = host_vars(instance)
            worker["k3s_node_name"] = f"{name}-{worker['ansible_host']}"
            workers[name] = worker
        else:
            raise ValueError(f"Unexpected cluster node role: {role}")

    if len(servers) != 1 or set(services) != set(workers):
        missing = ", ".join(sorted(set(services) - set(workers))) or "none"
        raise ValueError(f"Expected one server and one worker for each service. Servers: {len(servers)}. Missing workers: {missing}.")

    server = servers[0]
    tags = tag_map(server)
    return {
        "all": {
            "vars": {
                "ansible_connection": "amazon.aws.aws_ssm",
                "ansible_python_interpreter": "/usr/bin/python3",
                "ansible_aws_ssm_region": region,
                "ansible_aws_ssm_bucket_name": tags["EshopTransferBucket"],
                "ansible_aws_ssm_bucket_sse_mode": "AES256",
                "ansible_aws_ssm_document": f"{cluster}-ansible",
                "storefront_domain": tags["EshopDomain"],
            },
            "children": {
                "k3s_server": {"hosts": {"k3s-control-plane": host_vars(server)}},
                "k3s_workers": {"hosts": workers},
            },
        }
    }


def main():
    cluster = os.environ["ESHOP_CLUSTER_NAME"]
    region = os.environ["AWS_REGION"]
    services = json.loads(Path(__file__).with_name("services.json").read_text())
    result = subprocess.check_output(
        [
            "aws", "ec2", "describe-instances", "--region", region,
            "--filters", f"Name=tag:EshopCluster,Values={cluster}", "Name=instance-state-name,Values=running",
            "--query", "Reservations[].Instances[]", "--output", "json", "--no-cli-pager",
        ],
        text=True,
    )
    print(json.dumps(build_inventory(json.loads(result), services, cluster, region), indent=2))


if __name__ == "__main__":
    try:
        main()
    except (KeyError, ValueError, subprocess.CalledProcessError) as error:
        sys.exit(str(error))
