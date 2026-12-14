# 评测集(Eval Set)

- 文件:`questions.jsonl`,每行 `{"id","question","notes","expected_sql"}`
- 来源:数据团队真实代查记录为主干 + 业务同事补题(共识 Q19)
- 目标:50–100 题;验收基线 ≥85%(共识 Q2)
- `expected_sql` 为空 = 待补金标准;金标准由人工写定并评审后不再轻易改动
- **门禁规则(ADR-0003)**:改本体 → `mvn verify`(SHACL)→ 跑评测 → 低于基线禁止合并;线上错题 → 新增评测用例 + 本体补丁 PR
