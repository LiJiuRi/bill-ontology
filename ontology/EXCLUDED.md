# 排除清单:不进本体的表

冷启动时 `_bak / _copy1 / _temp / 迁移残留` 一律不建模。当前清单(来自 dst_db_bill 实查,2026-12-13):

- bill_base_info_0_2024_09_25, bill_base_info_eprod_delete_bak
- bill_adjustment_approval_form_copy1, bill_adjust_base_copy1
- bill_car_info_bak_20240410, bill_trade_order_record_bak_20240410
- bill_returned_bank_mark_info_bak202512
- bill_materia_return_record(拼写错误的废弃表,正确表为 bill_material_return_record)
- bill_no_pay_temp, bill_no_pay_temp_copy1
- bill(迁移异常日志表)

第一刀范围:主链路 25–30 张有效表(bill_base_info 族 / bill_expense_info / bill_pay_info / bill_returned_* / 核销)。
勾兑族(~20 张)、逾期族(~11 张)留给 M3;NC 镜像族(~10 张)不进本体,以业务表为准。

- bill_snapshot:B 端还车结算发起时保存的账单金额快照,不在主链路范围(2026-12-14 业务裁决,原 BillSnap 实体已删)
- bill_base_info_1 / _2 / _3:子账单历史分表已停用,仅 bill_base_info_0 在用(2026-12-14 业务确认);停用分表不进本体、不在查询白名单
- bill_trade_order_record:交易已移至上游交易系统,本表无实际业务(2026-12-14 业务裁决,原 TradeOrderRecord 实体及 tradeOf 关系已删)
- bill_booking:预定金业务不属于主链路(2026-12-14 业务裁决,原 Booking 实体及两个关系已删)
- 退款两表已定性:bill_refund_info=C端退车结算退款、bill_base_refund_info=B端退车结算退款(2026-12-14)
