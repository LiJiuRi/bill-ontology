# Turtle 文件 + git 为本体唯一事实源

本体存为 `ontology/` 下的 Turtle 文件,git 分支与 PR 是唯一的编辑和治理方式,SHACL 校验跑在 CI;不引入 triple store,控制台对本体只读。账单域本体规模(几百个类/属性)撑不起一个图数据库的运维成本,而 git diff 就是最好的评审界面。

## Considered Options

- **Oxigraph / GraphDB / Jena Fuseki**:等出现多作者并发编辑或本体对外服务的需求再议。
- **控制台在线编辑**:需要存储层和锁,复杂度翻倍,建模者的编辑器就是 IDE + PR。
