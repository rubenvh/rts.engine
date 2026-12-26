(ns rts.domain.regrowth-test
  (:require [clojure.test :refer [deftest is]]
            [rts.domain.regrowth :refer [regrown]]))

(deftest regrowth-follows-the-seasons
  (let [after-one-tick (fn [season] (regrown :food 25 50 season))]
    (is (> (after-one-tick :spring) 25))
    (is (> (after-one-tick :summer) (after-one-tick :spring)))
    (is (== 25 (after-one-tick :autumn)))
    (is (< (after-one-tick :winter) 25))))

(deftest regrowth-stays-between-empty-and-full
  (is (== 50 (regrown :food 50 50 :summer)))
  (is (== 50 (regrown :food 49.99 50 :summer)))
  (is (== 0 (regrown :food 0 50 :winter)))
  (is (== 0 (regrown :food 0.001 50 :winter))))

(deftest a-kind-without-growth-rates-does-not-change
  ;; e.g. stone: no regrowth on a human timescale, and no withering either
  (doseq [season [:spring :summer :autumn :winter]]
    (is (== 25 (regrown :stone 25 50 season)))))
