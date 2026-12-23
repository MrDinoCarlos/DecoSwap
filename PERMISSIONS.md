# Permissions

All administrative nodes default to server operators. `decoswap.admin` grants every listed DecoSwap permission.

| Permission | Controls |
|---|---|
| `decoswap.use`, `decoswap.help` | Base command and help |
| `decoswap.wand`, `decoswap.select`, `decoswap.anchor` | Editing tools |
| `decoswap.decoration.create` | Explicit legacy Decoration creation |
| `decoswap.decoration.save` | New saves |
| `decoswap.decoration.update` | Template overwrite |
| `decoswap.decoration.delete` | Deletion |
| `decoswap.decoration.pack` | Save/update and exact world removal |
| `decoswap.decoration.deploy` | Deployment |
| `decoswap.decoration.restore` | Safe restoration |
| `decoswap.decoration.info` | Lists, info, active and status |
| `decoswap.decoration.changes` | Compare a saved template and show changed objects with red outlines |
| `decoswap.group.create`, `.edit`, `.delete` | Group management |
| `decoswap.group.deploy`, `.restore` | Group world operations |
| `decoswap.capture.inventory` | Capture inventories and their items |
| `decoswap.capture.commandblock` | Capture enabled command blocks |
| `decoswap.capture.dangerous` | Capture enabled structure blocks and spawners |
| `decoswap.deploy.force` | Restore old blocking/home/pending records before forced placement |
| `decoswap.restore.force` | Restore conflicts and newer blocking deployments in order |
| `decoswap.recovery` | Recovery inspection and action |
| `decoswap.reload` | Safe plugin configuration reload |
| `decoswap.admin` | All nodes above |

Dangerous block categories must also be enabled in `config.yml`. Configuration is the global gate; permissions are the operator gate. Enabled block inventory capture requires `decoswap.capture.inventory`; entity equipment, vehicle inventories, and exact snapshots use separate capture paths. Ordinary save can automatically update an existing name after its initial save permission check. See the complete reference for action-specific permission behavior.
