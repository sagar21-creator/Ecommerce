-- Development sample data only (not loaded with the prod profile)
insert into category(name, handle) values
 ('Home','home'),('Kitchen','kitchen'),('Desk','desk'),('Accessories','accessories')
on conflict (handle) do nothing;

insert into product(category_id, title, handle, description, country_of_origin, features, specifications, status)
select c.id, v.title, v.handle, v.descr, 'India', v.features::jsonb, v.specs::jsonb, 'ACTIVE'
from (values
 ('home','Foldable Storage Box','foldable-storage-box','A collapsible box for clothes and books.','["Folds flat","Carry handles"]','{"Material":"Fabric"}'),
 ('kitchen','Spice Jar Set','spice-jar-set','Six clear jars with airtight lids.','["Airtight","Easy to label"]','{"Material":"Glass"}'),
 ('kitchen','Steel Water Bottle','steel-water-bottle','A leak resistant bottle for daily use.','["Leak resistant"]','{"Material":"Steel"}'),
 ('desk','Desk Organiser','desk-organiser','Keeps pens, phone and notes in one place.','["Five compartments"]','{"Material":"Wood"}'),
 ('desk','Spiral Notebook Pack','spiral-notebook-pack','Three ruled notebooks.','["160 pages each"]','{"Size":"A5"}'),
 ('accessories','Canvas Tote Bag','canvas-tote-bag','A sturdy everyday tote.','["Inner pocket"]','{"Material":"Canvas"}')
) v(cat, title, handle, descr, features, specs)
join category c on c.handle = v.cat
on conflict (handle) do nothing;

insert into variant(product_id, sku, options, mrp, price, stock, weight_grams)
select p.id, v.sku, v.options::jsonb, v.mrp, v.price, v.stock, v.grams
from (values
 ('foldable-storage-box','BOX-M','{"Size":"Medium"}',499,329,30,400),
 ('foldable-storage-box','BOX-L','{"Size":"Large"}',699,449,15,600),
 ('spice-jar-set','JAR-6','{}',599,399,40,1200),
 ('steel-water-bottle','BOT-750','{"Capacity":"750 ml"}',549,379,25,300),
 ('steel-water-bottle','BOT-1L','{"Capacity":"1 litre"}',650,449,0,380),
 ('desk-organiser','DESK-1','{}',799,549,12,700),
 ('spiral-notebook-pack','NOTE-3','{}',299,199,100,500),
 ('canvas-tote-bag','TOTE-NAT','{"Colour":"Natural"}',449,299,50,250),
 ('canvas-tote-bag','TOTE-BLK','{"Colour":"Black"}',449,319,20,250)
) v(handle, sku, options, mrp, price, stock, grams)
join product p on p.handle = v.handle
on conflict (sku) do nothing;

-- Sample coupons for testing the cart
insert into coupon(code, type, value, min_order, max_discount, starts_at, ends_at, per_customer_limit) values
 ('WELCOME10','PERCENT',10,499,150, now() - interval '1 day', now() + interval '10 years', 1),
 ('FLAT100','FLAT',100,999,null,   now() - interval '1 day', now() + interval '10 years', 1)
on conflict (code) do nothing;

-- Sample product pictures (served by the frontend from /public/sample)
insert into product_image(product_id, url, alt_text, position)
select p.id, v.url, v.alt, 0
from (values
 ('foldable-storage-box','/sample/box.svg','Foldable storage box'),
 ('spice-jar-set','/sample/jars.svg','Set of spice jars'),
 ('steel-water-bottle','/sample/bottle.svg','Steel water bottle'),
 ('desk-organiser','/sample/organiser.svg','Desk organiser'),
 ('spiral-notebook-pack','/sample/notebooks.svg','Pack of notebooks'),
 ('canvas-tote-bag','/sample/tote.svg','Canvas tote bag')
) v(handle, url, alt)
join product p on p.handle = v.handle
where not exists (select 1 from product_image i where i.product_id = p.id);

-- Sample collections
insert into collection(name, handle) values
 ('New arrivals','new-arrivals'),('Best sellers','best-sellers'),('Gift ideas','gift-ideas'),('Back to desk','back-to-desk')
on conflict (handle) do nothing;

insert into collection_product(collection_id, product_id, position)
select c.id, p.id, v.pos
from (values
 ('new-arrivals','desk-organiser',0),('new-arrivals','canvas-tote-bag',1),('new-arrivals','spiral-notebook-pack',2),
 ('best-sellers','steel-water-bottle',0),('best-sellers','spice-jar-set',1),('best-sellers','foldable-storage-box',2),
 ('gift-ideas','canvas-tote-bag',0),('gift-ideas','steel-water-bottle',1),('gift-ideas','spiral-notebook-pack',2),
 ('back-to-desk','desk-organiser',0),('back-to-desk','spiral-notebook-pack',1)
) v(col, prod, pos)
join collection c on c.handle = v.col
join product p on p.handle = v.prod
on conflict do nothing;
