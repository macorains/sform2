# --- !Ups
-- 管理画面の送信データ一覧（フォームごと・新しい順のページング）用
CREATE INDEX idx_postdata_form_hashed_id_created ON d_postdata (form_hashed_id, created, postdata_id);

# --- !Downs
DROP INDEX idx_postdata_form_hashed_id_created ON d_postdata;
