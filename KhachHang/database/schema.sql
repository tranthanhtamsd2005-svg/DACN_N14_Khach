--
-- PostgreSQL database dump
--

\restrict dsEd3dOpHVdpdPoFoAoj72B9rr3QditfyDQzCMDqSh9wz81OZcQYHhU9uRJRKVo

-- Dumped from database version 18.7
-- Dumped by pg_dump version 18.7

-- Started on 2026-11-21 21:34:16

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET transaction_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

--
-- TOC entry 7 (class 2615 OID 16428)
-- Name: cong_viec; Type: SCHEMA; Schema: -; Owner: postgres
--

CREATE SCHEMA cong_viec;


ALTER SCHEMA cong_viec OWNER TO postgres;

--
-- TOC entry 322 (class 1255 OID 17126)
-- Name: cap_nhat_trang_thai_cong_viec(character varying, character varying, character varying); Type: FUNCTION; Schema: cong_viec; Owner: postgres
--

CREATE FUNCTION cong_viec.cap_nhat_trang_thai_cong_viec(p_ma_don character varying, p_ma_tho character varying, p_trang_thai character varying) RETURNS boolean
    LANGUAGE plpgsql
    SET search_path TO 'cong_viec', 'public'
    AS $$
DECLARE v_so_dong INTEGER;
BEGIN
    IF p_trang_thai NOT IN ('DANG_LAM','HOAN_THANH') THEN
        RAISE EXCEPTION 'Thợ chỉ được chuyển sang DANG_LAM hoặc HOAN_THANH';
    END IF;
    UPDATE don_hang SET trang_thai=p_trang_thai
    WHERE ma_don=p_ma_don AND ma_tho=p_ma_tho
      AND ((p_trang_thai='DANG_LAM' AND trang_thai='DA_NHAN') OR
           (p_trang_thai='HOAN_THANH' AND trang_thai='DANG_LAM'));
    GET DIAGNOSTICS v_so_dong = ROW_COUNT;
    RETURN v_so_dong=1;
END; $$;


ALTER FUNCTION cong_viec.cap_nhat_trang_thai_cong_viec(p_ma_don character varying, p_ma_tho character varying, p_trang_thai character varying) OWNER TO postgres;

--
-- TOC entry 318 (class 1255 OID 17122)
-- Name: danh_sach_don_cho(character varying); Type: FUNCTION; Schema: cong_viec; Owner: postgres
--

CREATE FUNCTION cong_viec.danh_sach_don_cho(p_ma_tho character varying) RETURNS TABLE(ma_don character varying, ten_dich_vu character varying, ten_khu_vuc character varying, hinh_thuc_dat character varying, gio_hen timestamp with time zone, ngay_tao timestamp with time zone)
    LANGUAGE sql STABLE
    SET search_path TO 'cong_viec', 'public'
    AS $$
    SELECT dh.ma_don, dv.ten_dich_vu, kv.ten_khu_vuc, dh.hinh_thuc_dat, dh.gio_hen, dh.ngay_tao
    FROM don_hang dh
    JOIN dich_vu dv ON dv.ma_dich_vu=dh.ma_dich_vu
    JOIN khu_vuc kv ON kv.ma_khu_vuc=dh.ma_khu_vuc
    JOIN ho_so_tho hs ON hs.ma_tho=p_ma_tho
    JOIN tai_khoan tk ON tk.ma_tai_khoan=hs.ma_tho
    JOIN ky_nang_tho kn ON kn.ma_tho=hs.ma_tho AND kn.ma_dich_vu=dh.ma_dich_vu
    JOIN tho_khu_vuc tkv ON tkv.ma_tho=hs.ma_tho AND tkv.ma_khu_vuc=dh.ma_khu_vuc
    WHERE dh.trang_thai='CHO_NHAN' AND dh.ma_tho IS NULL
      AND hs.trang_thai_duyet='DA_DUYET' AND hs.trang_thai_san_sang
      AND tk.vai_tro='THO' AND tk.trang_thai='HOAT_DONG'
      AND NOT EXISTS (SELECT 1 FROM tu_choi_don tj WHERE tj.ma_don=dh.ma_don AND tj.ma_tho=p_ma_tho)
    ORDER BY dh.ngay_tao DESC;
$$;


ALTER FUNCTION cong_viec.danh_sach_don_cho(p_ma_tho character varying) OWNER TO postgres;

--
-- TOC entry 5419 (class 0 OID 0)
-- Dependencies: 318
-- Name: FUNCTION danh_sach_don_cho(p_ma_tho character varying); Type: COMMENT; Schema: cong_viec; Owner: postgres
--

COMMENT ON FUNCTION cong_viec.danh_sach_don_cho(p_ma_tho character varying) IS 'Chỉ trả tóm tắt; thợ phải đủ kỹ năng + khu vực + hồ sơ duyệt + sẵn sàng; ẩn đơn đã từ chối.';


--
-- TOC entry 321 (class 1255 OID 17125)
-- Name: huy_don_chua_nhan(character varying, character varying); Type: FUNCTION; Schema: cong_viec; Owner: postgres
--

CREATE FUNCTION cong_viec.huy_don_chua_nhan(p_ma_don character varying, p_ma_khach character varying) RETURNS boolean
    LANGUAGE plpgsql
    SET search_path TO 'cong_viec', 'public'
    AS $$
DECLARE v_so_dong INTEGER;
BEGIN
    PERFORM pg_advisory_xact_lock(hashtext(p_ma_don));
    UPDATE don_hang SET trang_thai='DA_HUY', ly_do_huy='Khách hủy khi chưa có thợ nhận'
    WHERE ma_don=p_ma_don AND ma_khach=p_ma_khach
      AND trang_thai='CHO_NHAN' AND ma_tho IS NULL;
    GET DIAGNOSTICS v_so_dong = ROW_COUNT;
    RETURN v_so_dong=1;
END; $$;


ALTER FUNCTION cong_viec.huy_don_chua_nhan(p_ma_don character varying, p_ma_khach character varying) OWNER TO postgres;

--
-- TOC entry 314 (class 1255 OID 17112)
-- Name: kiem_tra_chuyen_trang_thai_don(); Type: FUNCTION; Schema: cong_viec; Owner: postgres
--

CREATE FUNCTION cong_viec.kiem_tra_chuyen_trang_thai_don() RETURNS trigger
    LANGUAGE plpgsql
    SET search_path TO 'cong_viec', 'public'
    AS $$
DECLARE
    v_bao_hanh_gio INTEGER;
    v_phan_anh_gio INTEGER;
    v_gia_min NUMERIC(14,2);
    v_gia_max NUMERIC(14,2);
    v_dang_mo BOOLEAN;
BEGIN
    IF TG_OP = 'INSERT' THEN
        IF COALESCE(current_setting('app.dang_nap_mau', true), 'khong') <> 'co' THEN
            IF NEW.ma_yeu_cau IS NULL THEN
                RAISE EXCEPTION 'Đơn từ ứng dụng phải có ma_yeu_cau để chống tạo trùng';
            END IF;
            SELECT gia_thap_nhat, gia_cao_nhat, dang_hoat_dong
              INTO v_gia_min, v_gia_max, v_dang_mo
              FROM dich_vu WHERE ma_dich_vu = NEW.ma_dich_vu;
            IF NOT COALESCE(v_dang_mo,FALSE) THEN
                RAISE EXCEPTION 'Không được đặt dịch vụ đang đóng hoặc không tồn tại';
            END IF;
            -- Giá tại thời điểm tạo đơn phải độc lập với sửa giá về sau.
            NEW.gia_thap_nhat_ap_dung := v_gia_min;
            NEW.gia_cao_nhat_ap_dung := v_gia_max;
        END IF;
        IF NEW.trang_thai <> 'CHO_NHAN' OR NEW.ma_tho IS NOT NULL THEN
            -- Cho phép nạp dữ liệu lịch sử do thầy cung cấp qua biến session seed.
            IF COALESCE(current_setting('app.dang_nap_mau', true), 'khong') <> 'co' THEN
                RAISE EXCEPTION 'Đơn mới phải CHO_NHAN và chưa gán thợ';
            END IF;
        END IF;
        RETURN NEW;
    END IF;

    IF NEW.ma_khach IS DISTINCT FROM OLD.ma_khach OR
       NEW.ma_dich_vu IS DISTINCT FROM OLD.ma_dich_vu OR
       NEW.ma_khu_vuc IS DISTINCT FROM OLD.ma_khu_vuc THEN
        RAISE EXCEPTION 'Không được đổi khách, dịch vụ hoặc khu vực của đơn đã tạo';
    END IF;
    IF OLD.ma_tho IS NOT NULL AND NEW.ma_tho IS DISTINCT FROM OLD.ma_tho THEN
        RAISE EXCEPTION 'Không được đổi thợ đã nhận đơn';
    END IF;
    IF NEW.trang_thai IS DISTINCT FROM OLD.trang_thai THEN
        IF NOT (
            (OLD.trang_thai = 'CHO_NHAN' AND NEW.trang_thai IN ('DA_NHAN','DA_HUY')) OR
            (OLD.trang_thai = 'DA_NHAN' AND NEW.trang_thai IN ('DANG_LAM','DA_HUY')) OR
            (OLD.trang_thai = 'DANG_LAM' AND NEW.trang_thai IN ('HOAN_THANH','DA_HUY'))
        ) THEN
            RAISE EXCEPTION 'Chuyển trạng thái không hợp lệ: % -> %', OLD.trang_thai, NEW.trang_thai;
        END IF;
        IF NEW.trang_thai = 'DA_NHAN' THEN
            IF NEW.ma_tho IS NULL THEN RAISE EXCEPTION 'Phải gán thợ trước khi nhận đơn'; END IF;
            NEW.ngay_nhan := COALESCE(NEW.ngay_nhan, now());
        ELSIF NEW.trang_thai = 'DANG_LAM' THEN
            NEW.ngay_bat_dau_lam := COALESCE(NEW.ngay_bat_dau_lam, now());
        ELSIF NEW.trang_thai = 'HOAN_THANH' THEN
            NEW.ngay_hoan_thanh := COALESCE(NEW.ngay_hoan_thanh, now());
            SELECT bao_hanh_gio, phan_anh_gio INTO v_bao_hanh_gio, v_phan_anh_gio
              FROM dich_vu WHERE ma_dich_vu = NEW.ma_dich_vu;
            NEW.bao_hanh_gio_ap_dung := v_bao_hanh_gio;
            NEW.phan_anh_gio_ap_dung := v_phan_anh_gio;
            NEW.han_bao_hanh := CASE WHEN v_bao_hanh_gio > 0
                THEN NEW.ngay_hoan_thanh + make_interval(hours => v_bao_hanh_gio)
                ELSE NULL END;
        ELSIF NEW.trang_thai = 'DA_HUY' THEN
            NEW.ngay_huy := COALESCE(NEW.ngay_huy, now());
        END IF;
    END IF;
    RETURN NEW;
END; $$;


ALTER FUNCTION cong_viec.kiem_tra_chuyen_trang_thai_don() OWNER TO postgres;

--
-- TOC entry 316 (class 1255 OID 17116)
-- Name: kiem_tra_danh_gia(); Type: FUNCTION; Schema: cong_viec; Owner: postgres
--

CREATE FUNCTION cong_viec.kiem_tra_danh_gia() RETURNS trigger
    LANGUAGE plpgsql
    SET search_path TO 'cong_viec', 'public'
    AS $$
DECLARE v_don don_hang%ROWTYPE;
BEGIN
    SELECT * INTO v_don FROM don_hang WHERE ma_don = NEW.ma_don;
    IF NOT FOUND OR v_don.trang_thai <> 'HOAN_THANH' OR
       NEW.ma_khach <> v_don.ma_khach OR NEW.ma_tho <> v_don.ma_tho OR
       NEW.ngay_danh_gia < v_don.ngay_hoan_thanh OR
       NEW.ngay_danh_gia > v_don.ngay_hoan_thanh + INTERVAL '7 days' THEN
        RAISE EXCEPTION 'Đánh giá sai chủ đơn, sai thợ, sai trạng thái hoặc quá 7 ngày';
    END IF;
    RETURN NEW;
END; $$;


ALTER FUNCTION cong_viec.kiem_tra_danh_gia() OWNER TO postgres;

--
-- TOC entry 317 (class 1255 OID 17118)
-- Name: kiem_tra_phieu_ho_tro(); Type: FUNCTION; Schema: cong_viec; Owner: postgres
--

CREATE FUNCTION cong_viec.kiem_tra_phieu_ho_tro() RETURNS trigger
    LANGUAGE plpgsql
    SET search_path TO 'cong_viec', 'public'
    AS $$
DECLARE v_don don_hang%ROWTYPE;
BEGIN
    IF TG_OP = 'UPDATE' THEN RETURN NEW; END IF;
    SELECT * INTO v_don FROM don_hang WHERE ma_don=NEW.ma_don;
    IF NOT FOUND OR NEW.ma_khach <> v_don.ma_khach THEN
        RAISE EXCEPTION 'Chỉ khách tạo đơn được gửi yêu cầu hỗ trợ';
    END IF;
    IF NEW.loai_yeu_cau = 'BAO_HANH' THEN
        IF v_don.trang_thai <> 'HOAN_THANH' OR v_don.han_bao_hanh IS NULL OR
            NEW.ngay_tao > v_don.han_bao_hanh OR NEW.ngay_tao < v_don.ngay_hoan_thanh THEN
            RAISE EXCEPTION 'Không thể yêu cầu bảo hành khi đơn chưa xong hoặc đã hết hạn';
        END IF;
    ELSIF NEW.loai_yeu_cau IN ('KHIEU_NAI','PHAN_ANH_CHAT_LUONG') THEN
        IF v_don.trang_thai <> 'HOAN_THANH' THEN
            RAISE EXCEPTION 'Đơn chưa hoàn thành';
        END IF;
        IF NEW.loai_yeu_cau = 'KHIEU_NAI' AND
            NEW.ngay_tao > v_don.ngay_hoan_thanh + INTERVAL '7 days' THEN
            RAISE EXCEPTION 'Quá thời hạn khiếu nại 7 ngày';
        END IF;
        IF NEW.loai_yeu_cau = 'PHAN_ANH_CHAT_LUONG' AND
            NEW.ngay_tao > v_don.ngay_hoan_thanh + make_interval(hours => COALESCE(v_don.phan_anh_gio_ap_dung,168)) THEN
            RAISE EXCEPTION 'Quá hạn phản ánh chất lượng';
        END IF;
    END IF;
    RETURN NEW;
END; $$;


ALTER FUNCTION cong_viec.kiem_tra_phieu_ho_tro() OWNER TO postgres;

--
-- TOC entry 302 (class 1255 OID 17120)
-- Name: kiem_tra_thanh_toan_khai_bao(); Type: FUNCTION; Schema: cong_viec; Owner: postgres
--

CREATE FUNCTION cong_viec.kiem_tra_thanh_toan_khai_bao() RETURNS trigger
    LANGUAGE plpgsql
    SET search_path TO 'cong_viec', 'public'
    AS $$
DECLARE v_don don_hang%ROWTYPE;
BEGIN
    SELECT * INTO v_don FROM don_hang WHERE ma_don=NEW.ma_don;
    IF NOT FOUND OR v_don.trang_thai <> 'HOAN_THANH' OR NEW.ma_tho <> v_don.ma_tho THEN
        RAISE EXCEPTION 'Chỉ thợ đã hoàn thành đơn mới được ghi nhận thanh toán';
    END IF;
    RETURN NEW;
END; $$;


ALTER FUNCTION cong_viec.kiem_tra_thanh_toan_khai_bao() OWNER TO postgres;

--
-- TOC entry 315 (class 1255 OID 17114)
-- Name: luu_lich_su_trang_thai_don(); Type: FUNCTION; Schema: cong_viec; Owner: postgres
--

CREATE FUNCTION cong_viec.luu_lich_su_trang_thai_don() RETURNS trigger
    LANGUAGE plpgsql
    SET search_path TO 'cong_viec', 'public'
    AS $$
DECLARE v_nguoi VARCHAR(20);
BEGIN
    IF TG_OP = 'UPDATE' AND NEW.trang_thai IS NOT DISTINCT FROM OLD.trang_thai THEN
        RETURN NULL;
    END IF;
    v_nguoi := nullif(current_setting('app.ma_nguoi_thao_tac', true),'');
    INSERT INTO lich_su_trang_thai_don(ma_don,trang_thai_cu,trang_thai_moi,ma_nguoi_thuc_hien)
    VALUES (NEW.ma_don, CASE WHEN TG_OP = 'INSERT' THEN NULL ELSE OLD.trang_thai END,
            NEW.trang_thai, v_nguoi);
    RETURN NULL;
END; $$;


ALTER FUNCTION cong_viec.luu_lich_su_trang_thai_don() OWNER TO postgres;

--
-- TOC entry 319 (class 1255 OID 17123)
-- Name: nhan_don(character varying, character varying); Type: FUNCTION; Schema: cong_viec; Owner: postgres
--

CREATE FUNCTION cong_viec.nhan_don(p_ma_don character varying, p_ma_tho character varying) RETURNS boolean
    LANGUAGE plpgsql
    SET search_path TO 'cong_viec', 'public'
    AS $$
DECLARE v_so_dong INTEGER;
BEGIN
    PERFORM pg_advisory_xact_lock(hashtext(p_ma_don)); -- đồng bộ nhận/từ chối/hủy theo mã đơn
    UPDATE don_hang dh SET ma_tho=p_ma_tho, trang_thai='DA_NHAN'
    WHERE dh.ma_don=p_ma_don AND dh.trang_thai='CHO_NHAN' AND dh.ma_tho IS NULL
      AND EXISTS (
        SELECT 1 FROM ho_so_tho hs
        JOIN tai_khoan tk ON tk.ma_tai_khoan=hs.ma_tho
        JOIN ky_nang_tho kn ON kn.ma_tho=hs.ma_tho AND kn.ma_dich_vu=dh.ma_dich_vu
        JOIN tho_khu_vuc tkv ON tkv.ma_tho=hs.ma_tho AND tkv.ma_khu_vuc=dh.ma_khu_vuc
        WHERE hs.ma_tho=p_ma_tho AND hs.trang_thai_duyet='DA_DUYET'
          AND hs.trang_thai_san_sang AND tk.vai_tro='THO'
          AND tk.trang_thai='HOAT_DONG' 
      )
      AND NOT EXISTS (SELECT 1 FROM tu_choi_don tj WHERE tj.ma_don=dh.ma_don AND tj.ma_tho=p_ma_tho);
    GET DIAGNOSTICS v_so_dong = ROW_COUNT;
    RETURN v_so_dong=1;
END; $$;


ALTER FUNCTION cong_viec.nhan_don(p_ma_don character varying, p_ma_tho character varying) OWNER TO postgres;

--
-- TOC entry 5420 (class 0 OID 0)
-- Dependencies: 319
-- Name: FUNCTION nhan_don(p_ma_don character varying, p_ma_tho character varying); Type: COMMENT; Schema: cong_viec; Owner: postgres
--

COMMENT ON FUNCTION cong_viec.nhan_don(p_ma_don character varying, p_ma_tho character varying) IS 'Atomic UPDATE: nếu 2 thợ nhận đồng thời chỉ 1 TRUE, người còn lại FALSE. Backend dùng principal để xác thực p_ma_tho.';


--
-- TOC entry 320 (class 1255 OID 17124)
-- Name: tu_choi_don_hang(character varying, character varying); Type: FUNCTION; Schema: cong_viec; Owner: postgres
--

CREATE FUNCTION cong_viec.tu_choi_don_hang(p_ma_don character varying, p_ma_tho character varying) RETURNS boolean
    LANGUAGE plpgsql
    SET search_path TO 'cong_viec', 'public'
    AS $$
DECLARE
    v_so_dong INTEGER;
    v_trang_thai VARCHAR(20);
BEGIN
    PERFORM pg_advisory_xact_lock(hashtext(p_ma_don));
    -- Khóa bản ghi đơn để tránh từ chối đua với nhận đơn.
    SELECT trang_thai INTO v_trang_thai FROM don_hang
    WHERE ma_don=p_ma_don FOR UPDATE;
    IF NOT FOUND OR v_trang_thai <> 'CHO_NHAN' THEN
        RETURN FALSE;
    END IF;
    INSERT INTO tu_choi_don(ma_don,ma_tho)
    SELECT dc.ma_don,p_ma_tho FROM danh_sach_don_cho(p_ma_tho) dc
    WHERE dc.ma_don=p_ma_don
    ON CONFLICT DO NOTHING;
    GET DIAGNOSTICS v_so_dong = ROW_COUNT;
    RETURN v_so_dong=1;
END; $$;


ALTER FUNCTION cong_viec.tu_choi_don_hang(p_ma_don character varying, p_ma_tho character varying) OWNER TO postgres;

SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- TOC entry 236 (class 1259 OID 16709)
-- Name: anh_don_hang; Type: TABLE; Schema: cong_viec; Owner: postgres
--

CREATE TABLE cong_viec.anh_don_hang (
    ma_anh bigint NOT NULL,
    ma_don character varying(24) NOT NULL,
    duong_dan_anh text NOT NULL,
    dung_luong_byte integer,
    ngay_tao timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT anh_don_hang_dung_luong_byte_check CHECK (((dung_luong_byte >= 1) AND (dung_luong_byte <= 5242880)))
);


ALTER TABLE cong_viec.anh_don_hang OWNER TO postgres;

--
-- TOC entry 5421 (class 0 OID 0)
-- Dependencies: 236
-- Name: TABLE anh_don_hang; Type: COMMENT; Schema: cong_viec; Owner: postgres
--

COMMENT ON TABLE cong_viec.anh_don_hang IS 'Mỗi đơn tối đa 5 ảnh; kiểm tra số ảnh trong cùng giao dịch ở Backend.';


--
-- TOC entry 235 (class 1259 OID 16708)
-- Name: anh_don_hang_ma_anh_seq; Type: SEQUENCE; Schema: cong_viec; Owner: postgres
--

ALTER TABLE cong_viec.anh_don_hang ALTER COLUMN ma_anh ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME cong_viec.anh_don_hang_ma_anh_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 255 (class 1259 OID 16986)
-- Name: anh_phieu_ho_tro; Type: TABLE; Schema: cong_viec; Owner: postgres
--

CREATE TABLE cong_viec.anh_phieu_ho_tro (
    ma_anh bigint NOT NULL,
    ma_phieu bigint NOT NULL,
    duong_dan_anh text NOT NULL,
    ngay_tao timestamp with time zone DEFAULT now() NOT NULL
);


ALTER TABLE cong_viec.anh_phieu_ho_tro OWNER TO postgres;

--
-- TOC entry 254 (class 1259 OID 16985)
-- Name: anh_phieu_ho_tro_ma_anh_seq; Type: SEQUENCE; Schema: cong_viec; Owner: postgres
--

ALTER TABLE cong_viec.anh_phieu_ho_tro ALTER COLUMN ma_anh ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME cong_viec.anh_phieu_ho_tro_ma_anh_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 259 (class 1259 OID 17056)
-- Name: cau_hinh_he_thong; Type: TABLE; Schema: cong_viec; Owner: postgres
--

CREATE TABLE cong_viec.cau_hinh_he_thong (
    ten_cau_hinh character varying(90) NOT NULL,
    gia_tri character varying(100) NOT NULL,
    mo_ta text,
    ngay_cap_nhat timestamp with time zone DEFAULT now() NOT NULL
);


ALTER TABLE cong_viec.cau_hinh_he_thong OWNER TO postgres;

--
-- TOC entry 257 (class 1259 OID 17004)
-- Name: chi_phi_phat_sinh; Type: TABLE; Schema: cong_viec; Owner: postgres
--

CREATE TABLE cong_viec.chi_phi_phat_sinh (
    ma_chi_phi bigint NOT NULL,
    ma_don character varying(24) NOT NULL,
    noi_dung text NOT NULL,
    so_tien numeric(14,2) NOT NULL,
    trang_thai_dong_y character varying(20) DEFAULT 'CHO_DONG_Y'::character varying NOT NULL,
    cach_xac_nhan character varying(30),
    ngay_xac_nhan timestamp with time zone,
    ngay_tao timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chi_phi_phat_sinh_cach_xac_nhan_check CHECK (((cach_xac_nhan)::text = ANY ((ARRAY['TIN_NHAN'::character varying, 'TRUC_TIEP_GHI_CHU'::character varying])::text[]))),
    CONSTRAINT chi_phi_phat_sinh_check CHECK ((((trang_thai_dong_y)::text <> 'DA_DONG_Y'::text) OR ((cach_xac_nhan IS NOT NULL) AND (ngay_xac_nhan IS NOT NULL)))),
    CONSTRAINT chi_phi_phat_sinh_so_tien_check CHECK ((so_tien >= (0)::numeric)),
    CONSTRAINT chi_phi_phat_sinh_trang_thai_dong_y_check CHECK (((trang_thai_dong_y)::text = ANY ((ARRAY['CHO_DONG_Y'::character varying, 'DA_DONG_Y'::character varying, 'TU_CHOI'::character varying])::text[])))
);


ALTER TABLE cong_viec.chi_phi_phat_sinh OWNER TO postgres;

--
-- TOC entry 256 (class 1259 OID 17003)
-- Name: chi_phi_phat_sinh_ma_chi_phi_seq; Type: SEQUENCE; Schema: cong_viec; Owner: postgres
--

ALTER TABLE cong_viec.chi_phi_phat_sinh ALTER COLUMN ma_chi_phi ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME cong_viec.chi_phi_phat_sinh_ma_chi_phi_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 251 (class 1259 OID 16919)
-- Name: danh_gia; Type: TABLE; Schema: cong_viec; Owner: postgres
--

CREATE TABLE cong_viec.danh_gia (
    ma_don character varying(24) NOT NULL,
    ma_khach character varying(20) NOT NULL,
    ma_tho character varying(20) NOT NULL,
    so_sao smallint NOT NULL,
    noi_dung text,
    ngay_danh_gia timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT danh_gia_so_sao_check CHECK (((so_sao >= 1) AND (so_sao <= 5)))
);


ALTER TABLE cong_viec.danh_gia OWNER TO postgres;

--
-- TOC entry 5422 (class 0 OID 0)
-- Dependencies: 251
-- Name: TABLE danh_gia; Type: COMMENT; Schema: cong_viec; Owner: postgres
--

COMMENT ON TABLE cong_viec.danh_gia IS 'Mỗi đơn chỉ một đánh giá, đơn hoàn thành và trong 7 ngày; trigger kiểm soát.';


--
-- TOC entry 231 (class 1259 OID 16580)
-- Name: danh_muc_dich_vu; Type: TABLE; Schema: cong_viec; Owner: postgres
--

CREATE TABLE cong_viec.danh_muc_dich_vu (
    ma_danh_muc character varying(20) NOT NULL,
    ten_danh_muc character varying(120) NOT NULL,
    mo_ta text,
    dang_hoat_dong boolean DEFAULT true NOT NULL
);


ALTER TABLE cong_viec.danh_muc_dich_vu OWNER TO postgres;

--
-- TOC entry 228 (class 1259 OID 16512)
-- Name: dia_chi_khach_hang; Type: TABLE; Schema: cong_viec; Owner: postgres
--

CREATE TABLE cong_viec.dia_chi_khach_hang (
    ma_dia_chi bigint NOT NULL,
    ma_khach character varying(20) NOT NULL,
    ma_khu_vuc character varying(20) NOT NULL,
    ten_goi character varying(70),
    dia_chi_chi_tiet text NOT NULL,
    vi_do numeric(9,6),
    kinh_do numeric(9,6),
    mac_dinh boolean DEFAULT false NOT NULL,
    ngay_tao timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT dia_chi_khach_hang_check CHECK (((vi_do IS NULL) = (kinh_do IS NULL))),
    CONSTRAINT dia_chi_khach_hang_kinh_do_check CHECK (((kinh_do >= ('-180'::integer)::numeric) AND (kinh_do <= (180)::numeric))),
    CONSTRAINT dia_chi_khach_hang_vi_do_check CHECK (((vi_do >= ('-90'::integer)::numeric) AND (vi_do <= (90)::numeric)))
);


ALTER TABLE cong_viec.dia_chi_khach_hang OWNER TO postgres;

--
-- TOC entry 227 (class 1259 OID 16511)
-- Name: dia_chi_khach_hang_ma_dia_chi_seq; Type: SEQUENCE; Schema: cong_viec; Owner: postgres
--

ALTER TABLE cong_viec.dia_chi_khach_hang ALTER COLUMN ma_dia_chi ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME cong_viec.dia_chi_khach_hang_ma_dia_chi_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 232 (class 1259 OID 16593)
-- Name: dich_vu; Type: TABLE; Schema: cong_viec; Owner: postgres
--

CREATE TABLE cong_viec.dich_vu (
    ma_dich_vu character varying(20) NOT NULL,
    ma_danh_muc character varying(20) NOT NULL,
    ten_dich_vu character varying(150) NOT NULL,
    mo_ta text,
    gia_thap_nhat numeric(14,2) DEFAULT 0 NOT NULL,
    gia_cao_nhat numeric(14,2) DEFAULT 0 NOT NULL,
    bao_hanh_gio integer DEFAULT 0 NOT NULL,
    phan_anh_gio integer DEFAULT 168 NOT NULL,
    dang_hoat_dong boolean DEFAULT true NOT NULL,
    ngay_tao timestamp with time zone DEFAULT now() NOT NULL,
    ngay_cap_nhat timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT dich_vu_bao_hanh_gio_check CHECK ((bao_hanh_gio >= 0)),
    CONSTRAINT dich_vu_check CHECK ((gia_thap_nhat <= gia_cao_nhat)),
    CONSTRAINT dich_vu_gia_cao_nhat_check CHECK ((gia_cao_nhat >= (0)::numeric)),
    CONSTRAINT dich_vu_gia_thap_nhat_check CHECK ((gia_thap_nhat >= (0)::numeric)),
    CONSTRAINT dich_vu_phan_anh_gio_check CHECK ((phan_anh_gio >= 0))
);


ALTER TABLE cong_viec.dich_vu OWNER TO postgres;

--
-- TOC entry 5423 (class 0 OID 0)
-- Dependencies: 232
-- Name: COLUMN dich_vu.bao_hanh_gio; Type: COMMENT; Schema: cong_viec; Owner: postgres
--

COMMENT ON COLUMN cong_viec.dich_vu.bao_hanh_gio IS '30 ngày=720 giờ; 7 ngày=168 giờ; 0=không bảo hành. Giá trị snapshot khi hoàn thành.';


--
-- TOC entry 5424 (class 0 OID 0)
-- Dependencies: 232
-- Name: COLUMN dich_vu.phan_anh_gio; Type: COMMENT; Schema: cong_viec; Owner: postgres
--

COMMENT ON COLUMN cong_viec.dich_vu.phan_anh_gio IS 'Thời gian phản ánh chất lượng: 168 giờ thường; 24 giờ với dọn dẹp.';


--
-- TOC entry 260 (class 1259 OID 17067)
-- Name: doi_soat_tho; Type: TABLE; Schema: cong_viec; Owner: postgres
--

CREATE TABLE cong_viec.doi_soat_tho (
    ma_don character varying(24) NOT NULL,
    ma_tho character varying(20) NOT NULL,
    so_tien_phai_nop numeric(14,2) NOT NULL,
    han_nop timestamp with time zone NOT NULL,
    ngay_tho_bao_nop timestamp with time zone,
    ngay_admin_xac_nhan timestamp with time zone,
    trang_thai character varying(25) DEFAULT 'CHUA_NOP'::character varying NOT NULL,
    ghi_chu text,
    CONSTRAINT doi_soat_tho_so_tien_phai_nop_check CHECK ((so_tien_phai_nop > (0)::numeric)),
    CONSTRAINT doi_soat_tho_trang_thai_check CHECK (((trang_thai)::text = ANY ((ARRAY['CHUA_NOP'::character varying, 'THO_BAO_DA_NOP'::character varying, 'DA_XAC_NHAN'::character varying, 'CHENH_LECH'::character varying])::text[])))
);


ALTER TABLE cong_viec.doi_soat_tho OWNER TO postgres;

--
-- TOC entry 5425 (class 0 OID 0)
-- Dependencies: 260
-- Name: TABLE doi_soat_tho; Type: COMMENT; Schema: cong_viec; Owner: postgres
--

COMMENT ON TABLE cong_viec.doi_soat_tho IS 'Chỉ tạo nếu đã BẬT phí nền tảng và phí > 0; hạn 24h từ hoàn thành; đối soát thủ công.';


--
-- TOC entry 234 (class 1259 OID 16646)
-- Name: don_hang; Type: TABLE; Schema: cong_viec; Owner: postgres
--

CREATE TABLE cong_viec.don_hang (
    ma_don character varying(24) NOT NULL,
    ma_khach character varying(20) NOT NULL,
    ma_dich_vu character varying(20) NOT NULL,
    ma_khu_vuc character varying(20) NOT NULL,
    ma_tho character varying(20),
    ma_yeu_cau character varying(100),
    dia_chi_chi_tiet text NOT NULL,
    vi_do numeric(9,6),
    kinh_do numeric(9,6),
    mo_ta text NOT NULL,
    hinh_thuc_dat character varying(12) DEFAULT 'DAT_NGAY'::character varying NOT NULL,
    gio_hen timestamp with time zone,
    trang_thai character varying(20) DEFAULT 'CHO_NHAN'::character varying NOT NULL,
    gia_thap_nhat_ap_dung numeric(14,2) DEFAULT 0 NOT NULL,
    gia_cao_nhat_ap_dung numeric(14,2) DEFAULT 0 NOT NULL,
    bao_hanh_gio_ap_dung integer,
    phan_anh_gio_ap_dung integer,
    han_bao_hanh timestamp with time zone,
    ngay_tao timestamp with time zone DEFAULT now() NOT NULL,
    ngay_nhan timestamp with time zone,
    ngay_bat_dau_lam timestamp with time zone,
    ngay_hoan_thanh timestamp with time zone,
    ngay_huy timestamp with time zone,
    ly_do_huy text,
    CONSTRAINT don_hang_bao_hanh_gio_ap_dung_check CHECK ((bao_hanh_gio_ap_dung >= 0)),
    CONSTRAINT don_hang_check CHECK (((vi_do IS NULL) = (kinh_do IS NULL))),
    CONSTRAINT don_hang_check1 CHECK ((gia_thap_nhat_ap_dung <= gia_cao_nhat_ap_dung)),
    CONSTRAINT don_hang_check2 CHECK ((((hinh_thuc_dat)::text <> 'HEN_GIO'::text) OR (gio_hen IS NOT NULL))),
    CONSTRAINT don_hang_check3 CHECK ((((trang_thai)::text <> 'CHO_NHAN'::text) OR (ma_tho IS NULL))),
    CONSTRAINT don_hang_check4 CHECK ((((trang_thai)::text <> ALL ((ARRAY['DA_NHAN'::character varying, 'DANG_LAM'::character varying, 'HOAN_THANH'::character varying])::text[])) OR (ma_tho IS NOT NULL))),
    CONSTRAINT don_hang_check5 CHECK ((((trang_thai)::text <> 'HOAN_THANH'::text) OR (ngay_hoan_thanh IS NOT NULL))),
    CONSTRAINT don_hang_gia_cao_nhat_ap_dung_check CHECK ((gia_cao_nhat_ap_dung >= (0)::numeric)),
    CONSTRAINT don_hang_gia_thap_nhat_ap_dung_check CHECK ((gia_thap_nhat_ap_dung >= (0)::numeric)),
    CONSTRAINT don_hang_hinh_thuc_dat_check CHECK (((hinh_thuc_dat)::text = ANY ((ARRAY['DAT_NGAY'::character varying, 'HEN_GIO'::character varying])::text[]))),
    CONSTRAINT don_hang_kinh_do_check CHECK (((kinh_do >= ('-180'::integer)::numeric) AND (kinh_do <= (180)::numeric))),
    CONSTRAINT don_hang_phan_anh_gio_ap_dung_check CHECK ((phan_anh_gio_ap_dung >= 0)),
    CONSTRAINT don_hang_trang_thai_check CHECK (((trang_thai)::text = ANY ((ARRAY['CHO_NHAN'::character varying, 'DA_NHAN'::character varying, 'DANG_LAM'::character varying, 'HOAN_THANH'::character varying, 'DA_HUY'::character varying])::text[]))),
    CONSTRAINT don_hang_vi_do_check CHECK (((vi_do >= ('-90'::integer)::numeric) AND (vi_do <= (90)::numeric)))
);


ALTER TABLE cong_viec.don_hang OWNER TO postgres;

--
-- TOC entry 5426 (class 0 OID 0)
-- Dependencies: 234
-- Name: TABLE don_hang; Type: COMMENT; Schema: cong_viec; Owner: postgres
--

COMMENT ON TABLE cong_viec.don_hang IS 'Mỗi yêu cầu = một đơn duy nhất. Không tạo bản sao theo số thợ. ma_tho NULL khi CHO_NHAN.';


--
-- TOC entry 240 (class 1259 OID 16770)
-- Name: hanh_trinh_don; Type: TABLE; Schema: cong_viec; Owner: postgres
--

CREATE TABLE cong_viec.hanh_trinh_don (
    ma_don character varying(24) NOT NULL,
    ma_tho character varying(20) NOT NULL,
    tien_do character varying(20) DEFAULT 'CHUA_DI_CHUYEN'::character varying NOT NULL,
    gio_du_kien_den timestamp with time zone,
    gio_bat_dau_di timestamp with time zone,
    gio_da_den timestamp with time zone,
    dang_chia_se_gps boolean DEFAULT false NOT NULL,
    ngay_cap_nhat timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT hanh_trinh_don_tien_do_check CHECK (((tien_do)::text = ANY ((ARRAY['CHUA_DI_CHUYEN'::character varying, 'DANG_DI_CHUYEN'::character varying, 'DA_DEN_NOI'::character varying])::text[])))
);


ALTER TABLE cong_viec.hanh_trinh_don OWNER TO postgres;

--
-- TOC entry 5427 (class 0 OID 0)
-- Dependencies: 240
-- Name: TABLE hanh_trinh_don; Type: COMMENT; Schema: cong_viec; Owner: postgres
--

COMMENT ON TABLE cong_viec.hanh_trinh_don IS 'Tiến độ GPS độc lập với trạng thái đơn. CHUA_DI_CHUYEN/ DANG_DI_CHUYEN không thay DA_NHAN.';


--
-- TOC entry 229 (class 1259 OID 16541)
-- Name: ho_so_tho; Type: TABLE; Schema: cong_viec; Owner: postgres
--

CREATE TABLE cong_viec.ho_so_tho (
    ma_tho character varying(20) NOT NULL,
    duong_dan_cccd text,
    duong_dan_chung_chi text,
    trang_thai_duyet character varying(20) DEFAULT 'CHO_DUYET'::character varying NOT NULL,
    ly_do_tu_choi text,
    trang_thai_san_sang boolean DEFAULT false NOT NULL,
    ngay_duyet timestamp with time zone,
    ngay_cap_nhat timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT ho_so_tho_check CHECK ((((trang_thai_duyet)::text <> 'TU_CHOI'::text) OR (NULLIF(btrim(ly_do_tu_choi), ''::text) IS NOT NULL))),
    CONSTRAINT ho_so_tho_check1 CHECK (((NOT trang_thai_san_sang) OR ((trang_thai_duyet)::text = 'DA_DUYET'::text))),
    CONSTRAINT ho_so_tho_trang_thai_duyet_check CHECK (((trang_thai_duyet)::text = ANY ((ARRAY['CHO_DUYET'::character varying, 'DA_DUYET'::character varying, 'TU_CHOI'::character varying])::text[])))
);


ALTER TABLE cong_viec.ho_so_tho OWNER TO postgres;

--
-- TOC entry 5428 (class 0 OID 0)
-- Dependencies: 229
-- Name: TABLE ho_so_tho; Type: COMMENT; Schema: cong_viec; Owner: postgres
--

COMMENT ON TABLE cong_viec.ho_so_tho IS 'Giấy tờ lưu URL truy cập được kiểm soát, không lưu số CCCD dạng rõ. Thợ phải được duyệt.';


--
-- TOC entry 226 (class 1259 OID 16500)
-- Name: khu_vuc; Type: TABLE; Schema: cong_viec; Owner: postgres
--

CREATE TABLE cong_viec.khu_vuc (
    ma_khu_vuc character varying(20) NOT NULL,
    ten_khu_vuc character varying(150) NOT NULL,
    dang_hoat_dong boolean DEFAULT true NOT NULL
);


ALTER TABLE cong_viec.khu_vuc OWNER TO postgres;

--
-- TOC entry 233 (class 1259 OID 16627)
-- Name: ky_nang_tho; Type: TABLE; Schema: cong_viec; Owner: postgres
--

CREATE TABLE cong_viec.ky_nang_tho (
    ma_tho character varying(20) NOT NULL,
    ma_dich_vu character varying(20) NOT NULL,
    ngay_cap timestamp with time zone DEFAULT now() NOT NULL
);


ALTER TABLE cong_viec.ky_nang_tho OWNER TO postgres;

--
-- TOC entry 242 (class 1259 OID 16795)
-- Name: lich_su_gio_den; Type: TABLE; Schema: cong_viec; Owner: postgres
--

CREATE TABLE cong_viec.lich_su_gio_den (
    ma_lich_su bigint NOT NULL,
    ma_don character varying(24) NOT NULL,
    ma_tho character varying(20) NOT NULL,
    gio_cu timestamp with time zone,
    gio_moi timestamp with time zone NOT NULL,
    ly_do text,
    ngay_cap_nhat timestamp with time zone DEFAULT now() NOT NULL
);


ALTER TABLE cong_viec.lich_su_gio_den OWNER TO postgres;

--
-- TOC entry 241 (class 1259 OID 16794)
-- Name: lich_su_gio_den_ma_lich_su_seq; Type: SEQUENCE; Schema: cong_viec; Owner: postgres
--

ALTER TABLE cong_viec.lich_su_gio_den ALTER COLUMN ma_lich_su ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME cong_viec.lich_su_gio_den_ma_lich_su_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 239 (class 1259 OID 16747)
-- Name: lich_su_trang_thai_don; Type: TABLE; Schema: cong_viec; Owner: postgres
--

CREATE TABLE cong_viec.lich_su_trang_thai_don (
    ma_lich_su bigint NOT NULL,
    ma_don character varying(24) NOT NULL,
    trang_thai_cu character varying(20),
    trang_thai_moi character varying(20) NOT NULL,
    ma_nguoi_thuc_hien character varying(20),
    ngay_thay_doi timestamp with time zone DEFAULT now() NOT NULL,
    ghi_chu text
);


ALTER TABLE cong_viec.lich_su_trang_thai_don OWNER TO postgres;

--
-- TOC entry 238 (class 1259 OID 16746)
-- Name: lich_su_trang_thai_don_ma_lich_su_seq; Type: SEQUENCE; Schema: cong_viec; Owner: postgres
--

ALTER TABLE cong_viec.lich_su_trang_thai_don ALTER COLUMN ma_lich_su ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME cong_viec.lich_su_trang_thai_don_ma_lich_su_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 223 (class 1259 OID 16455)
-- Name: ma_xac_thuc_otp; Type: TABLE; Schema: cong_viec; Owner: postgres
--

CREATE TABLE cong_viec.ma_xac_thuc_otp (
    ma_otp bigint NOT NULL,
    so_dien_thoai character varying(20) NOT NULL,
    muc_dich character varying(20) NOT NULL,
    gia_tri_bam text NOT NULL,
    so_lan_nhap_sai smallint DEFAULT 0 NOT NULL,
    so_lan_gui_lai smallint DEFAULT 0 NOT NULL,
    ngay_tao timestamp with time zone DEFAULT now() NOT NULL,
    ngay_het_han timestamp with time zone DEFAULT (now() + '00:05:00'::interval) NOT NULL,
    ngay_su_dung timestamp with time zone,
    CONSTRAINT ma_xac_thuc_otp_check CHECK ((ngay_het_han > ngay_tao)),
    CONSTRAINT ma_xac_thuc_otp_muc_dich_check CHECK (((muc_dich)::text = ANY ((ARRAY['DANG_NHAP'::character varying, 'DANG_KY'::character varying, 'DOI_SDT'::character varying])::text[]))),
    CONSTRAINT ma_xac_thuc_otp_so_lan_gui_lai_check CHECK ((so_lan_gui_lai >= 0)),
    CONSTRAINT ma_xac_thuc_otp_so_lan_nhap_sai_check CHECK ((so_lan_nhap_sai >= 0))
);


ALTER TABLE cong_viec.ma_xac_thuc_otp OWNER TO postgres;

--
-- TOC entry 5429 (class 0 OID 0)
-- Dependencies: 223
-- Name: TABLE ma_xac_thuc_otp; Type: COMMENT; Schema: cong_viec; Owner: postgres
--

COMMENT ON TABLE cong_viec.ma_xac_thuc_otp IS 'Chỉ lưu mã OTP đã băm, hạn mặc định 5 phút. Giới hạn thử lại triển khai ở Backend.';


--
-- TOC entry 222 (class 1259 OID 16454)
-- Name: ma_xac_thuc_otp_ma_otp_seq; Type: SEQUENCE; Schema: cong_viec; Owner: postgres
--

ALTER TABLE cong_viec.ma_xac_thuc_otp ALTER COLUMN ma_otp ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME cong_viec.ma_xac_thuc_otp_ma_otp_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 262 (class 1259 OID 17093)
-- Name: nhat_ky_quan_tri; Type: TABLE; Schema: cong_viec; Owner: postgres
--

CREATE TABLE cong_viec.nhat_ky_quan_tri (
    ma_nhat_ky bigint NOT NULL,
    ma_nhan_vien character varying(20) NOT NULL,
    hanh_dong character varying(80) NOT NULL,
    loai_doi_tuong character varying(80) NOT NULL,
    ma_doi_tuong character varying(80) NOT NULL,
    noi_dung text,
    ngay_thuc_hien timestamp with time zone DEFAULT now() NOT NULL
);


ALTER TABLE cong_viec.nhat_ky_quan_tri OWNER TO postgres;

--
-- TOC entry 5430 (class 0 OID 0)
-- Dependencies: 262
-- Name: TABLE nhat_ky_quan_tri; Type: COMMENT; Schema: cong_viec; Owner: postgres
--

COMMENT ON TABLE cong_viec.nhat_ky_quan_tri IS 'Nhật ký chỉ thêm mới; tài khoản ứng dụng cần bị REVOKE quyền UPDATE/DELETE sau khi cấp role.';


--
-- TOC entry 261 (class 1259 OID 17092)
-- Name: nhat_ky_quan_tri_ma_nhat_ky_seq; Type: SEQUENCE; Schema: cong_viec; Owner: postgres
--

ALTER TABLE cong_viec.nhat_ky_quan_tri ALTER COLUMN ma_nhat_ky ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME cong_viec.nhat_ky_quan_tri_ma_nhat_ky_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 225 (class 1259 OID 16479)
-- Name: phien_dang_nhap; Type: TABLE; Schema: cong_viec; Owner: postgres
--

CREATE TABLE cong_viec.phien_dang_nhap (
    ma_phien bigint NOT NULL,
    ma_tai_khoan character varying(20) NOT NULL,
    ma_lam_moi_bam text NOT NULL,
    ngay_tao timestamp with time zone DEFAULT now() NOT NULL,
    ngay_het_han timestamp with time zone NOT NULL,
    ngay_thu_hoi timestamp with time zone,
    CONSTRAINT phien_dang_nhap_check CHECK ((ngay_het_han > ngay_tao))
);


ALTER TABLE cong_viec.phien_dang_nhap OWNER TO postgres;

--
-- TOC entry 224 (class 1259 OID 16478)
-- Name: phien_dang_nhap_ma_phien_seq; Type: SEQUENCE; Schema: cong_viec; Owner: postgres
--

ALTER TABLE cong_viec.phien_dang_nhap ALTER COLUMN ma_phien ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME cong_viec.phien_dang_nhap_ma_phien_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 253 (class 1259 OID 16949)
-- Name: phieu_ho_tro; Type: TABLE; Schema: cong_viec; Owner: postgres
--

CREATE TABLE cong_viec.phieu_ho_tro (
    ma_phieu bigint NOT NULL,
    ma_don character varying(24) NOT NULL,
    ma_khach character varying(20) NOT NULL,
    loai_yeu_cau character varying(35) NOT NULL,
    noi_dung text NOT NULL,
    trang_thai character varying(20) DEFAULT 'MOI'::character varying NOT NULL,
    ma_nhan_vien character varying(20),
    ket_qua character varying(20),
    ly_do_ket_qua text,
    ngay_tao timestamp with time zone DEFAULT now() NOT NULL,
    ngay_phan_hoi_dau timestamp with time zone,
    ngay_giai_quyet timestamp with time zone,
    CONSTRAINT phieu_ho_tro_check CHECK (((ket_qua IS NULL) OR ((trang_thai)::text = 'DA_GIAI_QUYET'::text))),
    CONSTRAINT phieu_ho_tro_ket_qua_check CHECK (((ket_qua)::text = ANY ((ARRAY['CHAP_NHAN'::character varying, 'TU_CHOI'::character varying, 'KHAC'::character varying])::text[]))),
    CONSTRAINT phieu_ho_tro_loai_yeu_cau_check CHECK (((loai_yeu_cau)::text = ANY ((ARRAY['KHIEU_NAI'::character varying, 'BAO_HANH'::character varying, 'HO_TRO'::character varying, 'TRE_HEN'::character varying, 'PHAN_ANH_CHAT_LUONG'::character varying, 'YEU_CAU_HUY'::character varying])::text[]))),
    CONSTRAINT phieu_ho_tro_trang_thai_check CHECK (((trang_thai)::text = ANY ((ARRAY['MOI'::character varying, 'DANG_XU_LY'::character varying, 'DA_GIAI_QUYET'::character varying])::text[])))
);


ALTER TABLE cong_viec.phieu_ho_tro OWNER TO postgres;

--
-- TOC entry 5431 (class 0 OID 0)
-- Dependencies: 253
-- Name: TABLE phieu_ho_tro; Type: COMMENT; Schema: cong_viec; Owner: postgres
--

COMMENT ON TABLE cong_viec.phieu_ho_tro IS 'Bảo hành và khiếu nại chung hàng đợi CSKH; bảo hành chỉ tạo khi đơn hoàn thành, còn hạn.';


--
-- TOC entry 252 (class 1259 OID 16948)
-- Name: phieu_ho_tro_ma_phieu_seq; Type: SEQUENCE; Schema: cong_viec; Owner: postgres
--

ALTER TABLE cong_viec.phieu_ho_tro ALTER COLUMN ma_phieu ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME cong_viec.phieu_ho_tro_ma_phieu_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 221 (class 1259 OID 16429)
-- Name: tai_khoan; Type: TABLE; Schema: cong_viec; Owner: postgres
--

CREATE TABLE cong_viec.tai_khoan (
    ma_tai_khoan character varying(20) NOT NULL,
    ten_dang_nhap character varying(50) NOT NULL,
    vai_tro character varying(20) NOT NULL,
    ho_ten character varying(120) NOT NULL,
    so_dien_thoai character varying(20),
    email character varying(255),
    mat_khau_hash text,
    anh_dai_dien text,
    trang_thai character varying(15) DEFAULT 'HOAT_DONG'::character varying NOT NULL,
    ngay_tao timestamp with time zone DEFAULT now() NOT NULL,
    ngay_cap_nhat timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT tai_khoan_trang_thai_check CHECK (((trang_thai)::text = ANY ((ARRAY['HOAT_DONG'::character varying, 'BI_KHOA'::character varying, 'DA_XOA'::character varying])::text[]))),
    CONSTRAINT tai_khoan_vai_tro_check CHECK (((vai_tro)::text = ANY ((ARRAY['KHACH'::character varying, 'THO'::character varying, 'QUAN_TRI'::character varying, 'CSKH'::character varying])::text[])))
);


ALTER TABLE cong_viec.tai_khoan OWNER TO postgres;

--
-- TOC entry 5432 (class 0 OID 0)
-- Dependencies: 221
-- Name: TABLE tai_khoan; Type: COMMENT; Schema: cong_viec; Owner: postgres
--

COMMENT ON TABLE cong_viec.tai_khoan IS 'Khách, thợ, quản trị viên và CSKH. Android dùng OTP; Admin dùng mật khẩu băm.';


--
-- TOC entry 258 (class 1259 OID 17028)
-- Name: thanh_toan_truc_tiep; Type: TABLE; Schema: cong_viec; Owner: postgres
--

CREATE TABLE cong_viec.thanh_toan_truc_tiep (
    ma_don character varying(24) NOT NULL,
    ma_tho character varying(20) NOT NULL,
    hinh_thuc character varying(20) NOT NULL,
    so_tien_khai_bao numeric(14,2) NOT NULL,
    ngay_khai_bao timestamp with time zone DEFAULT now() NOT NULL,
    ghi_chu text,
    trang_thai character varying(25) DEFAULT 'THO_KHAI_BAO'::character varying NOT NULL,
    CONSTRAINT thanh_toan_truc_tiep_hinh_thuc_check CHECK (((hinh_thuc)::text = ANY ((ARRAY['TIEN_MAT'::character varying, 'CHUYEN_KHOAN'::character varying])::text[]))),
    CONSTRAINT thanh_toan_truc_tiep_so_tien_khai_bao_check CHECK ((so_tien_khai_bao >= (0)::numeric)),
    CONSTRAINT thanh_toan_truc_tiep_trang_thai_check CHECK (((trang_thai)::text = ANY ((ARRAY['THO_KHAI_BAO'::character varying, 'CO_PHAN_ANH'::character varying])::text[])))
);


ALTER TABLE cong_viec.thanh_toan_truc_tiep OWNER TO postgres;

--
-- TOC entry 5433 (class 0 OID 0)
-- Dependencies: 258
-- Name: TABLE thanh_toan_truc_tiep; Type: COMMENT; Schema: cong_viec; Owner: postgres
--

COMMENT ON TABLE cong_viec.thanh_toan_truc_tiep IS 'Chỉ ghi nhận do thợ khai báo; KHÔNG lưu số tài khoản, KHÔNG làm cổng thanh toán.';


--
-- TOC entry 246 (class 1259 OID 16845)
-- Name: thiet_bi_thong_bao; Type: TABLE; Schema: cong_viec; Owner: postgres
--

CREATE TABLE cong_viec.thiet_bi_thong_bao (
    ma_thiet_bi bigint NOT NULL,
    ma_tai_khoan character varying(20) NOT NULL,
    ma_fcm text NOT NULL,
    ngay_cap_nhat timestamp with time zone DEFAULT now() NOT NULL
);


ALTER TABLE cong_viec.thiet_bi_thong_bao OWNER TO postgres;

--
-- TOC entry 245 (class 1259 OID 16844)
-- Name: thiet_bi_thong_bao_ma_thiet_bi_seq; Type: SEQUENCE; Schema: cong_viec; Owner: postgres
--

ALTER TABLE cong_viec.thiet_bi_thong_bao ALTER COLUMN ma_thiet_bi ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME cong_viec.thiet_bi_thong_bao_ma_thiet_bi_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 230 (class 1259 OID 16563)
-- Name: tho_khu_vuc; Type: TABLE; Schema: cong_viec; Owner: postgres
--

CREATE TABLE cong_viec.tho_khu_vuc (
    ma_tho character varying(20) NOT NULL,
    ma_khu_vuc character varying(20) NOT NULL
);


ALTER TABLE cong_viec.tho_khu_vuc OWNER TO postgres;

--
-- TOC entry 248 (class 1259 OID 16865)
-- Name: thong_bao; Type: TABLE; Schema: cong_viec; Owner: postgres
--

CREATE TABLE cong_viec.thong_bao (
    ma_thong_bao bigint NOT NULL,
    ma_nguoi_nhan character varying(20) NOT NULL,
    ma_don character varying(24),
    loai_thong_bao character varying(35) NOT NULL,
    noi_dung text NOT NULL,
    ma_su_kien character varying(160),
    da_doc boolean DEFAULT false NOT NULL,
    ngay_tao timestamp with time zone DEFAULT now() NOT NULL
);


ALTER TABLE cong_viec.thong_bao OWNER TO postgres;

--
-- TOC entry 247 (class 1259 OID 16864)
-- Name: thong_bao_ma_thong_bao_seq; Type: SEQUENCE; Schema: cong_viec; Owner: postgres
--

ALTER TABLE cong_viec.thong_bao ALTER COLUMN ma_thong_bao ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME cong_viec.thong_bao_ma_thong_bao_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 250 (class 1259 OID 16894)
-- Name: tin_nhan; Type: TABLE; Schema: cong_viec; Owner: postgres
--

CREATE TABLE cong_viec.tin_nhan (
    ma_tin_nhan bigint NOT NULL,
    ma_don character varying(24) NOT NULL,
    ma_nguoi_gui character varying(20) NOT NULL,
    noi_dung text NOT NULL,
    ngay_gui timestamp with time zone DEFAULT now() NOT NULL,
    da_doc boolean DEFAULT false NOT NULL
);


ALTER TABLE cong_viec.tin_nhan OWNER TO postgres;

--
-- TOC entry 5434 (class 0 OID 0)
-- Dependencies: 250
-- Name: TABLE tin_nhan; Type: COMMENT; Schema: cong_viec; Owner: postgres
--

COMMENT ON TABLE cong_viec.tin_nhan IS 'Backend phải kiểm tra người gửi là khách chủ đơn hoặc thợ được gán.';


--
-- TOC entry 249 (class 1259 OID 16893)
-- Name: tin_nhan_ma_tin_nhan_seq; Type: SEQUENCE; Schema: cong_viec; Owner: postgres
--

ALTER TABLE cong_viec.tin_nhan ALTER COLUMN ma_tin_nhan ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME cong_viec.tin_nhan_ma_tin_nhan_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 237 (class 1259 OID 16727)
-- Name: tu_choi_don; Type: TABLE; Schema: cong_viec; Owner: postgres
--

CREATE TABLE cong_viec.tu_choi_don (
    ma_don character varying(24) NOT NULL,
    ma_tho character varying(20) NOT NULL,
    ngay_tu_choi timestamp with time zone DEFAULT now() NOT NULL
);


ALTER TABLE cong_viec.tu_choi_don OWNER TO postgres;

--
-- TOC entry 263 (class 1259 OID 17141)
-- Name: v_danh_muc_chinh; Type: VIEW; Schema: cong_viec; Owner: postgres
--

CREATE VIEW cong_viec.v_danh_muc_chinh AS
 SELECT dm.ma_danh_muc,
    dm.ten_danh_muc,
    count(dv.ma_dich_vu) AS so_dich_vu
   FROM (cong_viec.danh_muc_dich_vu dm
     JOIN cong_viec.dich_vu dv ON (((dm.ma_danh_muc)::text = (dv.ma_danh_muc)::text)))
  WHERE ((dm.dang_hoat_dong = true) AND (dv.dang_hoat_dong = true))
  GROUP BY dm.ma_danh_muc, dm.ten_danh_muc;


ALTER VIEW cong_viec.v_danh_muc_chinh OWNER TO postgres;

--
-- TOC entry 264 (class 1259 OID 17147)
-- Name: v_dich_vu_co_the_dat; Type: VIEW; Schema: cong_viec; Owner: postgres
--

CREATE VIEW cong_viec.v_dich_vu_co_the_dat AS
 SELECT dv.ma_dich_vu,
    dv.ma_danh_muc,
    dm.ten_danh_muc,
    dv.ten_dich_vu,
    dv.mo_ta,
    dv.gia_thap_nhat,
    dv.gia_cao_nhat,
    dv.bao_hanh_gio,
    dv.phan_anh_gio
   FROM (cong_viec.dich_vu dv
     JOIN cong_viec.danh_muc_dich_vu dm ON (((dv.ma_danh_muc)::text = (dm.ma_danh_muc)::text)))
  WHERE ((dv.dang_hoat_dong = true) AND (dm.dang_hoat_dong = true));


ALTER VIEW cong_viec.v_dich_vu_co_the_dat OWNER TO postgres;

--
-- TOC entry 244 (class 1259 OID 16819)
-- Name: vi_tri_tho; Type: TABLE; Schema: cong_viec; Owner: postgres
--

CREATE TABLE cong_viec.vi_tri_tho (
    ma_vi_tri bigint NOT NULL,
    ma_don character varying(24) NOT NULL,
    ma_tho character varying(20) NOT NULL,
    vi_do numeric(9,6) NOT NULL,
    kinh_do numeric(9,6) NOT NULL,
    ngay_ghi_nhan timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT vi_tri_tho_kinh_do_check CHECK (((kinh_do >= ('-180'::integer)::numeric) AND (kinh_do <= (180)::numeric))),
    CONSTRAINT vi_tri_tho_vi_do_check CHECK (((vi_do >= ('-90'::integer)::numeric) AND (vi_do <= (90)::numeric)))
);


ALTER TABLE cong_viec.vi_tri_tho OWNER TO postgres;

--
-- TOC entry 5435 (class 0 OID 0)
-- Dependencies: 244
-- Name: TABLE vi_tri_tho; Type: COMMENT; Schema: cong_viec; Owner: postgres
--

COMMENT ON TABLE cong_viec.vi_tri_tho IS 'Chỉ ghi GPS khi có sự đồng ý, hành trình DANG_DI_CHUYEN; xóa theo lịch lưu trữ hạn chế.';


--
-- TOC entry 243 (class 1259 OID 16818)
-- Name: vi_tri_tho_ma_vi_tri_seq; Type: SEQUENCE; Schema: cong_viec; Owner: postgres
--

ALTER TABLE cong_viec.vi_tri_tho ALTER COLUMN ma_vi_tri ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME cong_viec.vi_tri_tho_ma_vi_tri_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 5177 (class 2606 OID 16721)
-- Name: anh_don_hang anh_don_hang_pkey; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.anh_don_hang
    ADD CONSTRAINT anh_don_hang_pkey PRIMARY KEY (ma_anh);


--
-- TOC entry 5207 (class 2606 OID 16997)
-- Name: anh_phieu_ho_tro anh_phieu_ho_tro_pkey; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.anh_phieu_ho_tro
    ADD CONSTRAINT anh_phieu_ho_tro_pkey PRIMARY KEY (ma_anh);


--
-- TOC entry 5213 (class 2606 OID 17066)
-- Name: cau_hinh_he_thong cau_hinh_he_thong_pkey; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.cau_hinh_he_thong
    ADD CONSTRAINT cau_hinh_he_thong_pkey PRIMARY KEY (ten_cau_hinh);


--
-- TOC entry 5209 (class 2606 OID 17022)
-- Name: chi_phi_phat_sinh chi_phi_phat_sinh_pkey; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.chi_phi_phat_sinh
    ADD CONSTRAINT chi_phi_phat_sinh_pkey PRIMARY KEY (ma_chi_phi);


--
-- TOC entry 5202 (class 2606 OID 16932)
-- Name: danh_gia danh_gia_pkey; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.danh_gia
    ADD CONSTRAINT danh_gia_pkey PRIMARY KEY (ma_don);


--
-- TOC entry 5162 (class 2606 OID 16590)
-- Name: danh_muc_dich_vu danh_muc_dich_vu_pkey; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.danh_muc_dich_vu
    ADD CONSTRAINT danh_muc_dich_vu_pkey PRIMARY KEY (ma_danh_muc);


--
-- TOC entry 5164 (class 2606 OID 16592)
-- Name: danh_muc_dich_vu danh_muc_dich_vu_ten_danh_muc_key; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.danh_muc_dich_vu
    ADD CONSTRAINT danh_muc_dich_vu_ten_danh_muc_key UNIQUE (ten_danh_muc);


--
-- TOC entry 5155 (class 2606 OID 16529)
-- Name: dia_chi_khach_hang dia_chi_khach_hang_pkey; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.dia_chi_khach_hang
    ADD CONSTRAINT dia_chi_khach_hang_pkey PRIMARY KEY (ma_dia_chi);


--
-- TOC entry 5166 (class 2606 OID 16621)
-- Name: dich_vu dich_vu_pkey; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.dich_vu
    ADD CONSTRAINT dich_vu_pkey PRIMARY KEY (ma_dich_vu);


--
-- TOC entry 5215 (class 2606 OID 17081)
-- Name: doi_soat_tho doi_soat_tho_pkey; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.doi_soat_tho
    ADD CONSTRAINT doi_soat_tho_pkey PRIMARY KEY (ma_don);


--
-- TOC entry 5170 (class 2606 OID 16684)
-- Name: don_hang don_hang_ma_khach_ma_yeu_cau_key; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.don_hang
    ADD CONSTRAINT don_hang_ma_khach_ma_yeu_cau_key UNIQUE (ma_khach, ma_yeu_cau);


--
-- TOC entry 5172 (class 2606 OID 16682)
-- Name: don_hang don_hang_pkey; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.don_hang
    ADD CONSTRAINT don_hang_pkey PRIMARY KEY (ma_don);


--
-- TOC entry 5184 (class 2606 OID 16783)
-- Name: hanh_trinh_don hanh_trinh_don_pkey; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.hanh_trinh_don
    ADD CONSTRAINT hanh_trinh_don_pkey PRIMARY KEY (ma_don);


--
-- TOC entry 5158 (class 2606 OID 16557)
-- Name: ho_so_tho ho_so_tho_pkey; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.ho_so_tho
    ADD CONSTRAINT ho_so_tho_pkey PRIMARY KEY (ma_tho);


--
-- TOC entry 5151 (class 2606 OID 16508)
-- Name: khu_vuc khu_vuc_pkey; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.khu_vuc
    ADD CONSTRAINT khu_vuc_pkey PRIMARY KEY (ma_khu_vuc);


--
-- TOC entry 5153 (class 2606 OID 16510)
-- Name: khu_vuc khu_vuc_ten_khu_vuc_key; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.khu_vuc
    ADD CONSTRAINT khu_vuc_ten_khu_vuc_key UNIQUE (ten_khu_vuc);


--
-- TOC entry 5168 (class 2606 OID 16635)
-- Name: ky_nang_tho ky_nang_tho_pkey; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.ky_nang_tho
    ADD CONSTRAINT ky_nang_tho_pkey PRIMARY KEY (ma_tho, ma_dich_vu);


--
-- TOC entry 5186 (class 2606 OID 16807)
-- Name: lich_su_gio_den lich_su_gio_den_pkey; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.lich_su_gio_den
    ADD CONSTRAINT lich_su_gio_den_pkey PRIMARY KEY (ma_lich_su);


--
-- TOC entry 5182 (class 2606 OID 16758)
-- Name: lich_su_trang_thai_don lich_su_trang_thai_don_pkey; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.lich_su_trang_thai_don
    ADD CONSTRAINT lich_su_trang_thai_don_pkey PRIMARY KEY (ma_lich_su);


--
-- TOC entry 5145 (class 2606 OID 16477)
-- Name: ma_xac_thuc_otp ma_xac_thuc_otp_pkey; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.ma_xac_thuc_otp
    ADD CONSTRAINT ma_xac_thuc_otp_pkey PRIMARY KEY (ma_otp);


--
-- TOC entry 5217 (class 2606 OID 17106)
-- Name: nhat_ky_quan_tri nhat_ky_quan_tri_pkey; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.nhat_ky_quan_tri
    ADD CONSTRAINT nhat_ky_quan_tri_pkey PRIMARY KEY (ma_nhat_ky);


--
-- TOC entry 5147 (class 2606 OID 16494)
-- Name: phien_dang_nhap phien_dang_nhap_ma_lam_moi_bam_key; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.phien_dang_nhap
    ADD CONSTRAINT phien_dang_nhap_ma_lam_moi_bam_key UNIQUE (ma_lam_moi_bam);


--
-- TOC entry 5149 (class 2606 OID 16492)
-- Name: phien_dang_nhap phien_dang_nhap_pkey; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.phien_dang_nhap
    ADD CONSTRAINT phien_dang_nhap_pkey PRIMARY KEY (ma_phien);


--
-- TOC entry 5205 (class 2606 OID 16968)
-- Name: phieu_ho_tro phieu_ho_tro_pkey; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.phieu_ho_tro
    ADD CONSTRAINT phieu_ho_tro_pkey PRIMARY KEY (ma_phieu);


--
-- TOC entry 5137 (class 2606 OID 16453)
-- Name: tai_khoan tai_khoan_email_key; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.tai_khoan
    ADD CONSTRAINT tai_khoan_email_key UNIQUE (email);


--
-- TOC entry 5139 (class 2606 OID 16447)
-- Name: tai_khoan tai_khoan_pkey; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.tai_khoan
    ADD CONSTRAINT tai_khoan_pkey PRIMARY KEY (ma_tai_khoan);


--
-- TOC entry 5141 (class 2606 OID 16451)
-- Name: tai_khoan tai_khoan_so_dien_thoai_key; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.tai_khoan
    ADD CONSTRAINT tai_khoan_so_dien_thoai_key UNIQUE (so_dien_thoai);


--
-- TOC entry 5143 (class 2606 OID 16449)
-- Name: tai_khoan tai_khoan_ten_dang_nhap_key; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.tai_khoan
    ADD CONSTRAINT tai_khoan_ten_dang_nhap_key UNIQUE (ten_dang_nhap);


--
-- TOC entry 5211 (class 2606 OID 17045)
-- Name: thanh_toan_truc_tiep thanh_toan_truc_tiep_pkey; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.thanh_toan_truc_tiep
    ADD CONSTRAINT thanh_toan_truc_tiep_pkey PRIMARY KEY (ma_don);


--
-- TOC entry 5191 (class 2606 OID 16858)
-- Name: thiet_bi_thong_bao thiet_bi_thong_bao_ma_fcm_key; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.thiet_bi_thong_bao
    ADD CONSTRAINT thiet_bi_thong_bao_ma_fcm_key UNIQUE (ma_fcm);


--
-- TOC entry 5193 (class 2606 OID 16856)
-- Name: thiet_bi_thong_bao thiet_bi_thong_bao_pkey; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.thiet_bi_thong_bao
    ADD CONSTRAINT thiet_bi_thong_bao_pkey PRIMARY KEY (ma_thiet_bi);


--
-- TOC entry 5160 (class 2606 OID 16569)
-- Name: tho_khu_vuc tho_khu_vuc_pkey; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.tho_khu_vuc
    ADD CONSTRAINT tho_khu_vuc_pkey PRIMARY KEY (ma_tho, ma_khu_vuc);


--
-- TOC entry 5196 (class 2606 OID 16881)
-- Name: thong_bao thong_bao_ma_su_kien_key; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.thong_bao
    ADD CONSTRAINT thong_bao_ma_su_kien_key UNIQUE (ma_su_kien);


--
-- TOC entry 5198 (class 2606 OID 16879)
-- Name: thong_bao thong_bao_pkey; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.thong_bao
    ADD CONSTRAINT thong_bao_pkey PRIMARY KEY (ma_thong_bao);


--
-- TOC entry 5200 (class 2606 OID 16908)
-- Name: tin_nhan tin_nhan_pkey; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.tin_nhan
    ADD CONSTRAINT tin_nhan_pkey PRIMARY KEY (ma_tin_nhan);


--
-- TOC entry 5179 (class 2606 OID 16735)
-- Name: tu_choi_don tu_choi_don_pkey; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.tu_choi_don
    ADD CONSTRAINT tu_choi_don_pkey PRIMARY KEY (ma_don, ma_tho);


--
-- TOC entry 5189 (class 2606 OID 16832)
-- Name: vi_tri_tho vi_tri_tho_pkey; Type: CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.vi_tri_tho
    ADD CONSTRAINT vi_tri_tho_pkey PRIMARY KEY (ma_vi_tri);


--
-- TOC entry 5173 (class 1259 OID 16705)
-- Name: ix_don_cho_khu_vuc_dich_vu; Type: INDEX; Schema: cong_viec; Owner: postgres
--

CREATE INDEX ix_don_cho_khu_vuc_dich_vu ON cong_viec.don_hang USING btree (ma_khu_vuc, ma_dich_vu, ngay_tao) WHERE ((trang_thai)::text = 'CHO_NHAN'::text);


--
-- TOC entry 5174 (class 1259 OID 16706)
-- Name: ix_don_khach; Type: INDEX; Schema: cong_viec; Owner: postgres
--

CREATE INDEX ix_don_khach ON cong_viec.don_hang USING btree (ma_khach, ngay_tao DESC);


--
-- TOC entry 5175 (class 1259 OID 16707)
-- Name: ix_don_tho; Type: INDEX; Schema: cong_viec; Owner: postgres
--

CREATE INDEX ix_don_tho ON cong_viec.don_hang USING btree (ma_tho, ngay_tao DESC) WHERE (ma_tho IS NOT NULL);


--
-- TOC entry 5180 (class 1259 OID 16769)
-- Name: ix_lich_su_don; Type: INDEX; Schema: cong_viec; Owner: postgres
--

CREATE INDEX ix_lich_su_don ON cong_viec.lich_su_trang_thai_don USING btree (ma_don, ngay_thay_doi);


--
-- TOC entry 5203 (class 1259 OID 16984)
-- Name: ix_phieu_ho_tro_trang_thai; Type: INDEX; Schema: cong_viec; Owner: postgres
--

CREATE INDEX ix_phieu_ho_tro_trang_thai ON cong_viec.phieu_ho_tro USING btree (trang_thai, ngay_tao);


--
-- TOC entry 5194 (class 1259 OID 16892)
-- Name: ix_thong_bao_nguoi_nhan; Type: INDEX; Schema: cong_viec; Owner: postgres
--

CREATE INDEX ix_thong_bao_nguoi_nhan ON cong_viec.thong_bao USING btree (ma_nguoi_nhan, ngay_tao DESC);


--
-- TOC entry 5187 (class 1259 OID 16843)
-- Name: ix_vi_tri_don_moi; Type: INDEX; Schema: cong_viec; Owner: postgres
--

CREATE INDEX ix_vi_tri_don_moi ON cong_viec.vi_tri_tho USING btree (ma_don, ngay_ghi_nhan DESC);


--
-- TOC entry 5156 (class 1259 OID 16540)
-- Name: uq_dia_chi_mac_dinh; Type: INDEX; Schema: cong_viec; Owner: postgres
--

CREATE UNIQUE INDEX uq_dia_chi_mac_dinh ON cong_viec.dia_chi_khach_hang USING btree (ma_khach) WHERE mac_dinh;


--
-- TOC entry 5260 (class 2620 OID 17113)
-- Name: don_hang trg_chuyen_trang_thai_don; Type: TRIGGER; Schema: cong_viec; Owner: postgres
--

CREATE TRIGGER trg_chuyen_trang_thai_don BEFORE INSERT OR UPDATE ON cong_viec.don_hang FOR EACH ROW EXECUTE FUNCTION cong_viec.kiem_tra_chuyen_trang_thai_don();


--
-- TOC entry 5262 (class 2620 OID 17117)
-- Name: danh_gia trg_kiem_tra_danh_gia; Type: TRIGGER; Schema: cong_viec; Owner: postgres
--

CREATE TRIGGER trg_kiem_tra_danh_gia BEFORE INSERT ON cong_viec.danh_gia FOR EACH ROW EXECUTE FUNCTION cong_viec.kiem_tra_danh_gia();


--
-- TOC entry 5263 (class 2620 OID 17119)
-- Name: phieu_ho_tro trg_kiem_tra_phieu; Type: TRIGGER; Schema: cong_viec; Owner: postgres
--

CREATE TRIGGER trg_kiem_tra_phieu BEFORE INSERT OR UPDATE ON cong_viec.phieu_ho_tro FOR EACH ROW EXECUTE FUNCTION cong_viec.kiem_tra_phieu_ho_tro();


--
-- TOC entry 5264 (class 2620 OID 17121)
-- Name: thanh_toan_truc_tiep trg_kiem_tra_thanh_toan; Type: TRIGGER; Schema: cong_viec; Owner: postgres
--

CREATE TRIGGER trg_kiem_tra_thanh_toan BEFORE INSERT OR UPDATE ON cong_viec.thanh_toan_truc_tiep FOR EACH ROW EXECUTE FUNCTION cong_viec.kiem_tra_thanh_toan_khai_bao();


--
-- TOC entry 5261 (class 2620 OID 17115)
-- Name: don_hang trg_lich_su_don; Type: TRIGGER; Schema: cong_viec; Owner: postgres
--

CREATE TRIGGER trg_lich_su_don AFTER INSERT OR UPDATE OF trang_thai ON cong_viec.don_hang FOR EACH ROW EXECUTE FUNCTION cong_viec.luu_lich_su_trang_thai_don();


--
-- TOC entry 5231 (class 2606 OID 16722)
-- Name: anh_don_hang anh_don_hang_ma_don_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.anh_don_hang
    ADD CONSTRAINT anh_don_hang_ma_don_fkey FOREIGN KEY (ma_don) REFERENCES cong_viec.don_hang(ma_don);


--
-- TOC entry 5253 (class 2606 OID 16998)
-- Name: anh_phieu_ho_tro anh_phieu_ho_tro_ma_phieu_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.anh_phieu_ho_tro
    ADD CONSTRAINT anh_phieu_ho_tro_ma_phieu_fkey FOREIGN KEY (ma_phieu) REFERENCES cong_viec.phieu_ho_tro(ma_phieu);


--
-- TOC entry 5254 (class 2606 OID 17023)
-- Name: chi_phi_phat_sinh chi_phi_phat_sinh_ma_don_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.chi_phi_phat_sinh
    ADD CONSTRAINT chi_phi_phat_sinh_ma_don_fkey FOREIGN KEY (ma_don) REFERENCES cong_viec.don_hang(ma_don);


--
-- TOC entry 5247 (class 2606 OID 16933)
-- Name: danh_gia danh_gia_ma_don_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.danh_gia
    ADD CONSTRAINT danh_gia_ma_don_fkey FOREIGN KEY (ma_don) REFERENCES cong_viec.don_hang(ma_don);


--
-- TOC entry 5248 (class 2606 OID 16938)
-- Name: danh_gia danh_gia_ma_khach_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.danh_gia
    ADD CONSTRAINT danh_gia_ma_khach_fkey FOREIGN KEY (ma_khach) REFERENCES cong_viec.tai_khoan(ma_tai_khoan);


--
-- TOC entry 5249 (class 2606 OID 16943)
-- Name: danh_gia danh_gia_ma_tho_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.danh_gia
    ADD CONSTRAINT danh_gia_ma_tho_fkey FOREIGN KEY (ma_tho) REFERENCES cong_viec.ho_so_tho(ma_tho);


--
-- TOC entry 5219 (class 2606 OID 16530)
-- Name: dia_chi_khach_hang dia_chi_khach_hang_ma_khach_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.dia_chi_khach_hang
    ADD CONSTRAINT dia_chi_khach_hang_ma_khach_fkey FOREIGN KEY (ma_khach) REFERENCES cong_viec.tai_khoan(ma_tai_khoan);


--
-- TOC entry 5220 (class 2606 OID 16535)
-- Name: dia_chi_khach_hang dia_chi_khach_hang_ma_khu_vuc_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.dia_chi_khach_hang
    ADD CONSTRAINT dia_chi_khach_hang_ma_khu_vuc_fkey FOREIGN KEY (ma_khu_vuc) REFERENCES cong_viec.khu_vuc(ma_khu_vuc);


--
-- TOC entry 5224 (class 2606 OID 16622)
-- Name: dich_vu dich_vu_ma_danh_muc_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.dich_vu
    ADD CONSTRAINT dich_vu_ma_danh_muc_fkey FOREIGN KEY (ma_danh_muc) REFERENCES cong_viec.danh_muc_dich_vu(ma_danh_muc);


--
-- TOC entry 5257 (class 2606 OID 17082)
-- Name: doi_soat_tho doi_soat_tho_ma_don_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.doi_soat_tho
    ADD CONSTRAINT doi_soat_tho_ma_don_fkey FOREIGN KEY (ma_don) REFERENCES cong_viec.don_hang(ma_don);


--
-- TOC entry 5258 (class 2606 OID 17087)
-- Name: doi_soat_tho doi_soat_tho_ma_tho_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.doi_soat_tho
    ADD CONSTRAINT doi_soat_tho_ma_tho_fkey FOREIGN KEY (ma_tho) REFERENCES cong_viec.ho_so_tho(ma_tho);


--
-- TOC entry 5227 (class 2606 OID 16690)
-- Name: don_hang don_hang_ma_dich_vu_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.don_hang
    ADD CONSTRAINT don_hang_ma_dich_vu_fkey FOREIGN KEY (ma_dich_vu) REFERENCES cong_viec.dich_vu(ma_dich_vu);


--
-- TOC entry 5228 (class 2606 OID 16685)
-- Name: don_hang don_hang_ma_khach_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.don_hang
    ADD CONSTRAINT don_hang_ma_khach_fkey FOREIGN KEY (ma_khach) REFERENCES cong_viec.tai_khoan(ma_tai_khoan);


--
-- TOC entry 5229 (class 2606 OID 16695)
-- Name: don_hang don_hang_ma_khu_vuc_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.don_hang
    ADD CONSTRAINT don_hang_ma_khu_vuc_fkey FOREIGN KEY (ma_khu_vuc) REFERENCES cong_viec.khu_vuc(ma_khu_vuc);


--
-- TOC entry 5230 (class 2606 OID 16700)
-- Name: don_hang don_hang_ma_tho_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.don_hang
    ADD CONSTRAINT don_hang_ma_tho_fkey FOREIGN KEY (ma_tho) REFERENCES cong_viec.ho_so_tho(ma_tho);


--
-- TOC entry 5236 (class 2606 OID 16784)
-- Name: hanh_trinh_don hanh_trinh_don_ma_don_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.hanh_trinh_don
    ADD CONSTRAINT hanh_trinh_don_ma_don_fkey FOREIGN KEY (ma_don) REFERENCES cong_viec.don_hang(ma_don);


--
-- TOC entry 5237 (class 2606 OID 16789)
-- Name: hanh_trinh_don hanh_trinh_don_ma_tho_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.hanh_trinh_don
    ADD CONSTRAINT hanh_trinh_don_ma_tho_fkey FOREIGN KEY (ma_tho) REFERENCES cong_viec.ho_so_tho(ma_tho);


--
-- TOC entry 5221 (class 2606 OID 16558)
-- Name: ho_so_tho ho_so_tho_ma_tho_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.ho_so_tho
    ADD CONSTRAINT ho_so_tho_ma_tho_fkey FOREIGN KEY (ma_tho) REFERENCES cong_viec.tai_khoan(ma_tai_khoan);


--
-- TOC entry 5225 (class 2606 OID 16641)
-- Name: ky_nang_tho ky_nang_tho_ma_dich_vu_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.ky_nang_tho
    ADD CONSTRAINT ky_nang_tho_ma_dich_vu_fkey FOREIGN KEY (ma_dich_vu) REFERENCES cong_viec.dich_vu(ma_dich_vu);


--
-- TOC entry 5226 (class 2606 OID 16636)
-- Name: ky_nang_tho ky_nang_tho_ma_tho_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.ky_nang_tho
    ADD CONSTRAINT ky_nang_tho_ma_tho_fkey FOREIGN KEY (ma_tho) REFERENCES cong_viec.ho_so_tho(ma_tho);


--
-- TOC entry 5238 (class 2606 OID 16808)
-- Name: lich_su_gio_den lich_su_gio_den_ma_don_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.lich_su_gio_den
    ADD CONSTRAINT lich_su_gio_den_ma_don_fkey FOREIGN KEY (ma_don) REFERENCES cong_viec.don_hang(ma_don);


--
-- TOC entry 5239 (class 2606 OID 16813)
-- Name: lich_su_gio_den lich_su_gio_den_ma_tho_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.lich_su_gio_den
    ADD CONSTRAINT lich_su_gio_den_ma_tho_fkey FOREIGN KEY (ma_tho) REFERENCES cong_viec.ho_so_tho(ma_tho);


--
-- TOC entry 5234 (class 2606 OID 16759)
-- Name: lich_su_trang_thai_don lich_su_trang_thai_don_ma_don_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.lich_su_trang_thai_don
    ADD CONSTRAINT lich_su_trang_thai_don_ma_don_fkey FOREIGN KEY (ma_don) REFERENCES cong_viec.don_hang(ma_don);


--
-- TOC entry 5235 (class 2606 OID 16764)
-- Name: lich_su_trang_thai_don lich_su_trang_thai_don_ma_nguoi_thuc_hien_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.lich_su_trang_thai_don
    ADD CONSTRAINT lich_su_trang_thai_don_ma_nguoi_thuc_hien_fkey FOREIGN KEY (ma_nguoi_thuc_hien) REFERENCES cong_viec.tai_khoan(ma_tai_khoan);


--
-- TOC entry 5259 (class 2606 OID 17107)
-- Name: nhat_ky_quan_tri nhat_ky_quan_tri_ma_nhan_vien_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.nhat_ky_quan_tri
    ADD CONSTRAINT nhat_ky_quan_tri_ma_nhan_vien_fkey FOREIGN KEY (ma_nhan_vien) REFERENCES cong_viec.tai_khoan(ma_tai_khoan);


--
-- TOC entry 5218 (class 2606 OID 16495)
-- Name: phien_dang_nhap phien_dang_nhap_ma_tai_khoan_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.phien_dang_nhap
    ADD CONSTRAINT phien_dang_nhap_ma_tai_khoan_fkey FOREIGN KEY (ma_tai_khoan) REFERENCES cong_viec.tai_khoan(ma_tai_khoan);


--
-- TOC entry 5250 (class 2606 OID 16969)
-- Name: phieu_ho_tro phieu_ho_tro_ma_don_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.phieu_ho_tro
    ADD CONSTRAINT phieu_ho_tro_ma_don_fkey FOREIGN KEY (ma_don) REFERENCES cong_viec.don_hang(ma_don);


--
-- TOC entry 5251 (class 2606 OID 16974)
-- Name: phieu_ho_tro phieu_ho_tro_ma_khach_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.phieu_ho_tro
    ADD CONSTRAINT phieu_ho_tro_ma_khach_fkey FOREIGN KEY (ma_khach) REFERENCES cong_viec.tai_khoan(ma_tai_khoan);


--
-- TOC entry 5252 (class 2606 OID 16979)
-- Name: phieu_ho_tro phieu_ho_tro_ma_nhan_vien_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.phieu_ho_tro
    ADD CONSTRAINT phieu_ho_tro_ma_nhan_vien_fkey FOREIGN KEY (ma_nhan_vien) REFERENCES cong_viec.tai_khoan(ma_tai_khoan);


--
-- TOC entry 5255 (class 2606 OID 17046)
-- Name: thanh_toan_truc_tiep thanh_toan_truc_tiep_ma_don_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.thanh_toan_truc_tiep
    ADD CONSTRAINT thanh_toan_truc_tiep_ma_don_fkey FOREIGN KEY (ma_don) REFERENCES cong_viec.don_hang(ma_don);


--
-- TOC entry 5256 (class 2606 OID 17051)
-- Name: thanh_toan_truc_tiep thanh_toan_truc_tiep_ma_tho_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.thanh_toan_truc_tiep
    ADD CONSTRAINT thanh_toan_truc_tiep_ma_tho_fkey FOREIGN KEY (ma_tho) REFERENCES cong_viec.ho_so_tho(ma_tho);


--
-- TOC entry 5242 (class 2606 OID 16859)
-- Name: thiet_bi_thong_bao thiet_bi_thong_bao_ma_tai_khoan_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.thiet_bi_thong_bao
    ADD CONSTRAINT thiet_bi_thong_bao_ma_tai_khoan_fkey FOREIGN KEY (ma_tai_khoan) REFERENCES cong_viec.tai_khoan(ma_tai_khoan);


--
-- TOC entry 5222 (class 2606 OID 16575)
-- Name: tho_khu_vuc tho_khu_vuc_ma_khu_vuc_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.tho_khu_vuc
    ADD CONSTRAINT tho_khu_vuc_ma_khu_vuc_fkey FOREIGN KEY (ma_khu_vuc) REFERENCES cong_viec.khu_vuc(ma_khu_vuc);


--
-- TOC entry 5223 (class 2606 OID 16570)
-- Name: tho_khu_vuc tho_khu_vuc_ma_tho_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.tho_khu_vuc
    ADD CONSTRAINT tho_khu_vuc_ma_tho_fkey FOREIGN KEY (ma_tho) REFERENCES cong_viec.ho_so_tho(ma_tho);


--
-- TOC entry 5243 (class 2606 OID 16887)
-- Name: thong_bao thong_bao_ma_don_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.thong_bao
    ADD CONSTRAINT thong_bao_ma_don_fkey FOREIGN KEY (ma_don) REFERENCES cong_viec.don_hang(ma_don);


--
-- TOC entry 5244 (class 2606 OID 16882)
-- Name: thong_bao thong_bao_ma_nguoi_nhan_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.thong_bao
    ADD CONSTRAINT thong_bao_ma_nguoi_nhan_fkey FOREIGN KEY (ma_nguoi_nhan) REFERENCES cong_viec.tai_khoan(ma_tai_khoan);


--
-- TOC entry 5245 (class 2606 OID 16909)
-- Name: tin_nhan tin_nhan_ma_don_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.tin_nhan
    ADD CONSTRAINT tin_nhan_ma_don_fkey FOREIGN KEY (ma_don) REFERENCES cong_viec.don_hang(ma_don);


--
-- TOC entry 5246 (class 2606 OID 16914)
-- Name: tin_nhan tin_nhan_ma_nguoi_gui_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.tin_nhan
    ADD CONSTRAINT tin_nhan_ma_nguoi_gui_fkey FOREIGN KEY (ma_nguoi_gui) REFERENCES cong_viec.tai_khoan(ma_tai_khoan);


--
-- TOC entry 5232 (class 2606 OID 16736)
-- Name: tu_choi_don tu_choi_don_ma_don_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.tu_choi_don
    ADD CONSTRAINT tu_choi_don_ma_don_fkey FOREIGN KEY (ma_don) REFERENCES cong_viec.don_hang(ma_don);


--
-- TOC entry 5233 (class 2606 OID 16741)
-- Name: tu_choi_don tu_choi_don_ma_tho_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.tu_choi_don
    ADD CONSTRAINT tu_choi_don_ma_tho_fkey FOREIGN KEY (ma_tho) REFERENCES cong_viec.ho_so_tho(ma_tho);


--
-- TOC entry 5240 (class 2606 OID 16833)
-- Name: vi_tri_tho vi_tri_tho_ma_don_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.vi_tri_tho
    ADD CONSTRAINT vi_tri_tho_ma_don_fkey FOREIGN KEY (ma_don) REFERENCES cong_viec.don_hang(ma_don);


--
-- TOC entry 5241 (class 2606 OID 16838)
-- Name: vi_tri_tho vi_tri_tho_ma_tho_fkey; Type: FK CONSTRAINT; Schema: cong_viec; Owner: postgres
--

ALTER TABLE ONLY cong_viec.vi_tri_tho
    ADD CONSTRAINT vi_tri_tho_ma_tho_fkey FOREIGN KEY (ma_tho) REFERENCES cong_viec.ho_so_tho(ma_tho);


-- Completed on 2026-11-21 21:34:16

--
-- PostgreSQL database dump complete
--

\unrestrict dsEd3dOpHVdpdPoFoAoj72B9rr3QditfyDQzCMDqSh9wz81OZcQYHhU9uRJRKVo

