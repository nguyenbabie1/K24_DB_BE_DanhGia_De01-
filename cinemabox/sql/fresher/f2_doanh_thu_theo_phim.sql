-- F2. Doanh thu theo phim (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
select m.title,
    coalesce(sum(b.quantity), 0) as so_ve,
    coalesce(sum(b.total_amount), 0) as doanh_thu
from movies m
left join bookings b on b.movie_id = m.id and b.status = 'confirmed'
left join showtime s on s.movie_id = m.id
group by m.id, m.title
order by doanh_thu desc, m.title asc;