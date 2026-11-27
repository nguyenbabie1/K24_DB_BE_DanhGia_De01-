-- F1. Lệnh CREATE TABLE reviews (xem đề). Chỉ tạo bảng reviews, không sửa bảng có sẵn.
create table reviews (
    id bigint auto_increment primary key,
    customer_id bigint not null,
    movie_id bigint not null,
    rating int not null,
    content varchar(500),
    create_at timestamp not null default current_timestamp,
    constraint fk_rev_customers foreign key (customer_id) references customers(id),
    constraint fk_rev_movies foreign key (movie_id) references movies(id),
    constraint ck_rev_rating check (rating between 1 and 5)
    constraint uq_rev unique (customer_id, movie_id)
);